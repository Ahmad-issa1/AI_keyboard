package com.wasimaster.wmkeyboard.core.semantic

import com.wasimaster.wmkeyboard.core.text.GemmaTokenizer
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * What a text or a picture becomes before EmbeddingGemma 2's encoder sees it,
 * worked out the way LiteRT-LM's own embedding engine does it, so the
 * vectors agree with the model's published behaviour. Pure arithmetic: the
 * interpreter calls are [EmbeddingRuntime]'s.
 *
 * A text is `<bos>`, its tokens, `<eos>`, with a prefix that tells the model
 * what the text is for: a search typed by the user ([Role.QUERY]) or a thing
 * to be found ([Role.DOCUMENT]). A picture is `<bos>`, `<|image>`, the vision
 * tower's soft tokens, the end-of-image vector and `<eos>`, with no words at
 * all. Both go through the same encoder into the same space, so a typed query
 * is compared with texts and pictures alike.
 */
object EmbeddingInput {

    /** Width of a token embedding, and of the vision adapter's soft tokens. */
    const val WIDTH = 512

    /** Length of the vectors the encoder answers with. */
    const val DIMENSIONS = 768

    /** The encoder's signatures, `encoder_1x<n>`, short to long. Longer ones exist and are never loaded. */
    val SEQUENCE_LENGTHS = intArrayOf(128, 256, 512)

    /** Tokens a query keeps. A search box holds a few words. */
    const val MAX_QUERY_TOKENS = 128

    /**
     * Tokens a stored text keeps, its start. A long note is found by what it
     * opens with; the whole of it would cost a longer signature for every
     * note and buy little.
     */
    const val MAX_DOCUMENT_TOKENS = 256

    /** Characters read from a stored text before it is tokenized at all. */
    const val MAX_DOCUMENT_CHARS = 2_000

    enum class Role(val prefix: String) {
        QUERY("task: search result | query: "),
        DOCUMENT("title: none | text: "),
    }

    /**
     * [text] as the encoder's token ids, `<bos>` and `<eos>` included. Too
     * long and it is cut, keeping `<eos>` last, as LiteRT-LM truncates.
     */
    fun tokens(tokenizer: GemmaTokenizer, text: String, role: Role): IntArray {
        return IntArray(0)
    }

    /** The shortest signature that holds [length] tokens, or the longest one when none does. */
    fun sequenceLength(length: Int): Int =
        SEQUENCE_LENGTHS.firstOrNull { it >= length } ?: SEQUENCE_LENGTHS.last()

    // ---- Pictures --------------------------------------------------------------

    /** Side of one patch, in pixels. */
    const val PATCH = 16

    /** Patches pooled into one soft token, per side. */
    const val POOL = 3

    /**
     * Soft tokens per picture: the vision tower's `vision_70` signature. The
     * other one, 140, costs twice the time and memory, and on the photos it
     * was checked with it ranked no better.
     */
    const val IMAGE_TOKENS = 70

    /** Patches per picture: [IMAGE_TOKENS] pooled [POOL]×[POOL]. */
    const val MAX_PATCHES = IMAGE_TOKENS * POOL * POOL

    /** Values per patch: 16×16 RGB. */
    const val PATCH_VALUES = PATCH * PATCH * 3

    /**
     * The size a [width]×[height] picture is scaled to: its own shape, as
     * close to [MAX_PATCHES] patches as whole pooled blocks allow
     * (LiteRT-LM's `GetAspectRatioPreservingSize`). Returns width and height.
     */
    fun imageSize(width: Int, height: Int): IntArray {
        return IntArray(0)
    }

    /**
     * Cuts [pixels] (ARGB, [width]×[height], already scaled to [imageSize])
     * into the vision tower's input: [patches] gets [PATCH_VALUES] floats in
     * 0..1 per patch, rows of patches left to right, top to bottom, each patch
     * row-major RGB; [positions] gets each patch's column and row, and -1 for
     * the unused slots after the last. Transparent pixels are laid on white,
     * since a sticker's empty corners are not black. Returns the patch count.
     */
    fun patches(pixels: IntArray, width: Int, height: Int, patches: FloatArray, positions: IntArray): Int {
        return 0
    }

    /** Scales [vector] to unit length in place, and returns it. */
    fun normalize(vector: FloatArray): FloatArray {
        var sum = 0.0
        for (v in vector) sum += v * v
        if (sum <= 0.0) return vector
        val scale = (1.0 / sqrt(sum)).toFloat()
        for (k in vector.indices) vector[k] *= scale
        return vector
    }
}
