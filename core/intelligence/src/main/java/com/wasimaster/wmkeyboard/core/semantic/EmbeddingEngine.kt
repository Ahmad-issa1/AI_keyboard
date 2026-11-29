package com.wasimaster.wmkeyboard.core.semantic

import android.content.Context
import android.graphics.Bitmap
import com.wasimaster.wmkeyboard.core.text.GemmaTokenizer
import java.io.Closeable

/**
 * EmbeddingGemma 2 in this process: [GemmaTokenizer] and [TokenTable] on
 * this side, the graphs behind [EmbeddingRuntime] on the other. Built only
 * inside [EmbeddingService]'s process, because a loaded text encoder holds a
 * few hundred megabytes (the interpreter unpacks its int4 weights for the
 * CPU), and that must never count against the keyboard's own process.
 *
 * Opens what it needs on first use and keeps it until [close]: the vision
 * tower only for pictures, and it can be let go alone with [closeVision].
 * Not thread-safe; the service runs it on one thread.
 *
 * The text encoder runs on the NPU when this phone's build of it
 * ([SemanticNpu]) is downloaded, the NPU runtime is here and the build has
 * not failed on this phone before; otherwise on the CPU. A build that will
 * not load or answer is marked failed in [SemanticNpu.verdicts] and the CPU
 * encoder takes the same text, so a search never comes back empty for it.
 */
internal class EmbeddingEngine(private val context: Context) : Closeable {

    private var tokenizer: GemmaTokenizer? = null
    private var table: TokenTable? = null
    private var runtime: EmbeddingRuntime? = null
    private var visionOpen = false

    /** The [AcceleratorVerdicts.key] of the NPU encoder while it is the one open. */
    private var npuKey: String? = null
    private var imageEnd: FloatArray? = null

    private val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

    private val dir get() = context.noBackupFilesDir

    /** One unit vector per text, in order. Throws when the text pack is missing or will not load. */
    fun texts(texts: List<String>, role: EmbeddingInput.Role): List<FloatArray> {
        return emptyList()
    }

    /** [bitmap] as a unit vector in the same space as the texts. Throws when the pictures pack is missing. */
    fun image(bitmap: Bitmap): FloatArray {
        openText()
        openVision()
        val tokenizer = checkNotNull(tokenizer)
        val table = checkNotNull(table)
        val size = EmbeddingInput.imageSize(bitmap.width, bitmap.height)
        val readable = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val scaled = Bitmap.createScaledBitmap(readable, size[0], size[1], true)
        val pixels = IntArray(size[0] * size[1])
        scaled.getPixels(pixels, 0, size[0], 0, 0, size[0], size[1])
        if (scaled !== readable) scaled.recycle()
        if (readable !== bitmap) readable.recycle()

        val patches = FloatArray(EmbeddingInput.MAX_PATCHES * EmbeddingInput.PATCH_VALUES)
        val positions = IntArray(EmbeddingInput.MAX_PATCHES * 2)
        EmbeddingInput.patches(pixels, size[0], size[1], patches, positions)
        val soft = FloatArray(EmbeddingInput.IMAGE_TOKENS * EmbeddingInput.WIDTH)
        val tokens = checkNotNull(runtime).see(patches, positions, soft)

        // <bos>, <|image>, the soft tokens, the end-of-image vector, <eos>.
        val width = EmbeddingInput.WIDTH
        val length = tokens + 4
        val rows = FloatArray(length * width)
        table.row(tokenizer.bosId, rows, 0)
        table.row(tokenizer.idOf(IMAGE_START), rows, width)
        System.arraycopy(soft, 0, rows, 2 * width, tokens * width)
        System.arraycopy(checkNotNull(imageEnd), 0, rows, (tokens + 2) * width, width)
        table.row(tokenizer.eosId, rows, (tokens + 3) * width)
        val out = FloatArray(EmbeddingInput.DIMENSIONS)
        run(rows, length, out)
        return EmbeddingInput.normalize(out)
    }

    /** The encoder, on the NPU while that holds, else on the CPU, which then keeps it. */
    private fun run(rows: FloatArray, length: Int, out: FloatArray) {
        // Disabled in custom slim build
    }

    /**
     * Opens this phone's NPU encoder on [bridge] when it can: downloaded, the
     * runtime here, no failure on record. False leaves [bridge] for the CPU.
     */
    private fun openText() {
        // Disabled in custom slim build
    }

    private fun openVision() {
        // Disabled in custom slim build
    }

    /** Lets the vision tower go, keeping the text side for queries. */
    fun closeVision() {
        // Disabled in custom slim build
    }

    override fun close() {
        // Disabled in custom slim build
    }

    private companion object {
        const val TAG = "EmbeddingEngine"

        /** The token that opens a picture in the sequence. */
        const val IMAGE_START = "<|image>"
    }
}
