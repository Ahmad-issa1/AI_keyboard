package com.wasimaster.wmkeyboard.core.upscale

import kotlin.math.roundToInt

/**
 * The upscaler's pixel arithmetic, apart from Android and from MNN so it can
 * be tested on the computer: cutting a picture into tiles, feeding one to the
 * network, and putting what comes back where it belongs.
 *
 * Pixels are non-premultiplied ARGB ints, which is what `Bitmap.getPixels`
 * hands over. The network sees RGB from 0 to 1 in NCHW order.
 *
 * A tile is read with [UpscaleModels.CONTEXT] pixels of the picture around
 * it (the picture's own edge pixel repeated past its border), which the
 * network eats, so tile seams fall where the network could see across them.
 * Every tile has the same input size, the last row and column included: MNN
 * prepares a network for one input shape and redoes that for each new one.
 */
object UpscaleTiles {

    /** One tile: where it sits in the small picture, and how much of it is picture. */
    data class Tile(val x: Int, val y: Int, val width: Int, val height: Int)

    /** The tile side for a [width] by [height] picture: [UpscaleModels.TILE], or less for a small picture. */
    fun side(width: Int, height: Int): Int =
        minOf(UpscaleModels.TILE, roundUp(maxOf(width, height), ALIGN))

    /** Every tile of a [width] by [height] picture, row by row. */
    fun tiles(width: Int, height: Int, side: Int): List<Tile> {
        return emptyList()
    }

    /**
     * Runs [network] over every tile of a [width] by [height] picture and
     * hands each result to [put] at its place in the picture twice the size:
     * x, y, width, height, opaque RGB pixels. [network] takes one tile's input
     * (3 × inSide × inSide) with its side and answers 3 × 2·side × 2·side.
     * False as soon as [cancelled] says so, between two tiles.
     */
    fun pass(
        pixels: IntArray,
        width: Int,
        height: Int,
        network: (input: FloatArray, inSide: Int) -> FloatArray,
        cancelled: () -> Boolean,
        put: (x: Int, y: Int, w: Int, h: Int, rgb: IntArray) -> Unit,
    ): Boolean {
        return false
    }

    /**
     * [pass] for the NPU's build of the network: a graph fixed at one input,
     * [UpscaleModels.NPU_INPUT] square, channels last (H × W × RGB) in and out.
     * Every tile is [UpscaleModels.TILE] with its context, whatever the
     * picture's size; a tile past the picture's edge reads the edge repeated,
     * and only the part of the answer that is picture is kept.
     */
    fun passChannelsLast(
        pixels: IntArray,
        width: Int,
        height: Int,
        network: (input: FloatArray) -> FloatArray,
        cancelled: () -> Boolean,
        put: (x: Int, y: Int, w: Int, h: Int, rgb: IntArray) -> Unit,
    ): Boolean {
        return false
    }

    /** [input], channels last: (row × inSide + col) × 3 + channel. */
    fun inputChannelsLast(pixels: IntArray, width: Int, height: Int, x0: Int, y0: Int, inSide: Int, out: FloatArray) {
        // Disabled in custom slim build
    }

    /** [output] for a channels-last answer (outSide × outSide × RGB). */
    fun outputChannelsLast(output: FloatArray, outSide: Int, tile: Tile): IntArray {
        return IntArray(0)
    }

    /**
     * The network's input for the square at ([x0], [y0]) of side [inSide] in
     * a [width] by [height] picture, into [out] (3 × inSide × inSide). Places
     * outside the picture take the nearest edge pixel.
     */
    fun input(pixels: IntArray, width: Int, height: Int, x0: Int, y0: Int, inSide: Int, out: FloatArray) {
        // Disabled in custom slim build
    }

    /**
     * The part of the network's [output] (3 × outSide × outSide, RGB from 0 to
     * 1, twice the tile's side) that belongs to [tile], as opaque RGB ints:
     * all of it, or its top left for a tile cut short by the picture's edge.
     */
    fun output(output: FloatArray, outSide: Int, tile: Tile): IntArray {
        return IntArray(0)
    }

    /**
     * [pixels]' alpha as an opaque grey picture, for the network to enlarge
     * like any other: an edge drawn by it stays as crisp as the colour beside it.
     */
    fun alphaAsGrey(pixels: IntArray): IntArray = IntArray(pixels.size) {
        val a = pixels[it] ushr 24
        OPAQUE or (a shl 16) or (a shl 8) or a
    }

    /** The alpha a grey pixel the network drew stands for: the mean of its three channels. */
    fun greyToAlpha(p: Int): Int = (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF) + 1) / 3

    private fun channel(v: Float): Int = (v * 255f).roundToInt().coerceIn(0, 255)

    /**
     * Gives every fully transparent pixel of [pixels] the colour of the
     * visible pixels nearest it, in place. What sits under a transparent pixel
     * is whatever the encoder left there, often black, and the network would
     * draw it into the edge of the sticker as a dark fringe. Spread out a ring
     * at a time for [rings] rings; anything further away takes the average
     * visible colour, since nothing that far from an edge is ever seen.
     */
    fun bleed(pixels: IntArray, width: Int, height: Int, rings: Int = BLEED_RINGS) {
        // Disabled in custom slim build
    }

    /** The mean colour of the known pixels around [i], whose own pixel is unknown. */
    /** Whether any pixel of [pixels] is less than opaque. */
    fun hasAlpha(pixels: IntArray): Boolean = pixels.any { (it ushr 24) != 0xFF }

    /**
     * The largest of [UpscaleModels.FACTORS] that keeps a [width] by [height]
     * picture within [maxEdge] on its long side, or 0 when even the smallest
     * would not.
     */
    fun largestFactor(width: Int, height: Int, maxEdge: Int): Int =
        UpscaleModels.FACTORS.filter { maxOf(width, height) * it <= maxEdge }.maxOrNull() ?: 0

    private fun roundUp(v: Int, to: Int): Int = (v + to - 1) / to * to

    /** Tile sides are multiples of this. */
    private const val ALIGN = 8
    private const val OPAQUE = 0xFF shl 24
    private const val ALPHA_MASK = 0xFF shl 24

    /** Alpha at or under this is "fully transparent" to [bleed]: invisible after rounding. */
    private const val TRANSPARENT = 0

    /** Past [UpscaleModels.CONTEXT], the furthest the network reads from an edge, with room to spare. */
    const val BLEED_RINGS = 16
}
