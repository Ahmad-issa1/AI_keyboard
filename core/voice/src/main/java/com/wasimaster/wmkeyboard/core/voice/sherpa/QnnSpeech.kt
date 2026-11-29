package com.wasimaster.wmkeyboard.core.voice.sherpa

import com.wasimaster.wmkeyboard.core.voice.executorch.EtModel
import java.io.File

/**
 * Parakeet and Moonshine on a Snapdragon NPU: k2-fsa's QNN context binaries
 * ([EtModel.npu]) through sherpa-onnx's QNN recognizers ([SherpaQnnNative]).
 *
 * A set of binaries is compiled for one clip length ([EtModel.npuSeconds]):
 * sherpa-onnx pads a shorter clip to it with silence, so a short phrase costs
 * a whole bucket on the NPU, and cuts a longer one. So a clip goes to the
 * shortest bucket of the same model on the device that holds it whole, the
 * one already open when that one does, and a clip longer than every bucket is
 * cut into pieces at its quietest moments ([cuts]) and decoded piece by piece.
 *
 * One recognizer is open at a time; opening one closes ExecuTorch's programs
 * first, and [EtNative.programs] closes this one, so the NPU build and a CPU
 * build never sit in memory together. Every call runs on
 * [EtNative.dispatcher], the thread Parakeet and Moonshine already use.
 */
object QnnSpeech {

    private const val SAMPLE_RATE = 16_000

    /** How far back from a piece's limit [cuts] looks for a pause: 3 s. */
    private const val LOOKBACK_SAMPLES = 3 * SAMPLE_RATE

    /** The window [cuts] measures loudness over: 20 ms. */
    private const val WINDOW_SAMPLES = 320

    private var recognizer = 0L
    private var recognizerModel: EtModel? = null
    private var recognizerDir: String? = null

    /** Whether a recognizer is open, so a memory trim knows there is something to free. Any thread. */
    @Volatile var isOpen: Boolean = false
        private set

    /** The model folder loaded right now, or null; for the Resources screen. Any thread. */
    fun loadedModel(): File? = recognizerDir?.takeIf { isOpen }?.let(::File)

    /**
     * Whether an NPU build can run in this process now: the QNN library
     * loaded and the chip's QNN runtime unpacked. Asks for whichever module
     * is missing, so a later dictation finds it. Unpacks the runtime the
     * first time (up to ~50 MB), so never on the main thread.
     */
    fun usable(): Boolean {
        return false
    }

    /** Opens [model]'s shortest bucket ahead of a clip. Throws when it will not load. */
    fun warm(filesDir: File, model: EtModel) {
        // Disabled in custom slim build
    }

    /**
     * The first [count] samples of [pcm] (16 kHz mono, in [-1, 1]) as text.
     * Throws when the binaries will not load.
     */
    fun transcribe(filesDir: File, model: EtModel, pcm: FloatArray, count: Int = pcm.size): String {
        return ""
    }

    /**
     * Two pieces of one clip, with a space between them unless either side
     * is in a script written without spaces (Japanese, from Parakeet's
     * Japanese build). Pure, for a test.
     */
    internal fun join(before: String, after: String): String = when {
        before.isEmpty() -> after
        after.isEmpty() -> before
        unspaced(before.last()) || unspaced(after.first()) -> before + after
        else -> "$before $after"
    }

    private fun unspaced(c: Char): Boolean = when (Character.UnicodeScript.of(c.code)) {
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
        -> true
        else -> c in '\u3000'..'\u303f' || c in '\uff00'..'\uffef'
    }

    /** Closes the open recognizer. On [EtNative.dispatcher] only, so never under a running decode. */
    fun release() {
        // Disabled in custom slim build
    }

    /**
     * [model] and its siblings on the device: the other buckets of the same
     * model for the same chip, shortest first. [model] itself is always one,
     * downloaded or not, so a missing file fails where it is opened.
     */
    private fun buckets(filesDir: File, model: EtModel): List<EtModel> {
        return emptyList()
    }

    /**
     * The bucket a clip of [samples] goes to: [open] when it is one of
     * [buckets] and holds the clip whole (no reload mid-dictation), else the
     * shortest that holds it, else the longest, whose pieces [cuts] makes.
     */
    internal fun pick(buckets: List<EtModel>, open: EtModel?, samples: Int): EtModel {
        open?.takeIf { o -> buckets.any { it.id == o.id } && o.npuSamples >= samples }?.let { return it }
        return buckets.firstOrNull { it.npuSamples >= samples } ?: buckets.last()
    }

    /**
     * The first [count] samples of [pcm] as pieces of at most [max] samples,
     * each cut in the quietest 20 ms of the [LOOKBACK_SAMPLES] before its
     * limit, so a word is rarely split. Pure arithmetic, for a test.
     */
    internal fun cuts(pcm: FloatArray, count: Int, max: Int): List<IntRange> {
        return emptyList()
    }

    /** [model]'s recognizer, opened if it is not the one open. */
    private fun open(filesDir: File, model: EtModel): Long {
        return 0L
    }
}
