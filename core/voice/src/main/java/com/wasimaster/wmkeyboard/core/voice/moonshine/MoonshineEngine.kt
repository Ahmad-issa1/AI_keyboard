package com.wasimaster.wmkeyboard.core.voice.moonshine

import com.wasimaster.wmkeyboard.core.voice.executorch.EtModel
import com.wasimaster.wmkeyboard.core.voice.executorch.EtNpuCatalog
import com.wasimaster.wmkeyboard.core.voice.executorch.EtRunner
import com.wasimaster.wmkeyboard.core.voice.executorch.EtStore
import com.wasimaster.wmkeyboard.core.voice.executorch.PieceVocab
import java.io.File
import kotlin.math.ceil

/**
 * Offline Moonshine: Useful Sensors' Moonshine Tiny, a 27M-parameter English
 * encoder-decoder made for short phrases on small devices, run on [EtNative].
 * Unlike Whisper it reads the clip at its own length instead of padding it to
 * 30 seconds, so a short phrase costs a short encode.
 *
 * Two programs: the encoder takes raw audio, and the decoder's
 * `forward_cached` takes the tokens so far plus the encoder's output and
 * returns them with the next token on the end, keeping its attention cache
 * inside the program between calls. Every call runs on [EtNative.dispatcher].
 *
 * An NPU build ([EtModel.npu], k2-fsa's QNN context binaries for one
 * Snapdragon chip, compiled for 10 s clips) runs through [QnnSpeech] instead,
 * on the same thread; a longer clip is decoded in pieces. An ExecuTorch NPU
 * build ([EtModel.etNpu], for a Snapdragon or a Dimensity) is the encoder
 * alone, compiled for one clip length, beside the CPU build's decoder: each
 * piece is padded with silence to that length, and a failure hands the clip
 * to the CPU build and is remembered ([EtNpu.orCpuTwin]).
 */
object MoonshineEngine {

    const val ENCODER = "moonshine_tiny_xnnpack_encoder.pte"
    const val DECODER = "moonshine_tiny_xnnpack_decoder.pte"
    const val TOKENIZER = "moonshine_tiny_tokenizer.json"

    private const val START = 1L
    private const val END = 2L

    /**
     * Tokens a second of speech can plausibly fill. Moonshine's own guidance
     * caps generation near this, which is what keeps a decoder that has fallen
     * into repeating itself from running to its limit.
     */
    private const val TOKENS_PER_SECOND = 6.5

    private var vocab: PieceVocab? = null
    private var vocabPath: String? = null

    private fun files(filesDir: File, model: EtModel) = listOf(
        EtStore.file(filesDir, model, if (model.etNpu != null) EtNpuCatalog.ENCODER_FILE else ENCODER),
        EtStore.file(filesDir, model, DECODER),
    )

    /** Opens [model] ahead of a clip. On [EtNative.dispatcher] only. Throws when it will not load. */
    fun warm(filesDir: File, model: EtModel) {
        // Disabled in custom slim build
    }

    /** [pcm] (16 kHz mono, in [-1, 1]) as text. On [EtNative.dispatcher] only. */
    fun transcribe(filesDir: File, chosen: EtModel, pcm: FloatArray): String {
        return ""
    }

    /** The longest clip the encoder takes, in samples: 30 s. */
    fun maxSamples(encoder: EtRunner): Int =
        encoder.shape("forward")?.inputs?.firstOrNull()?.dims?.lastOrNull()?.toInt() ?: 16_000 * 30

    /**
     * An ExecuTorch NPU build: the clip in pieces no longer than the
     * encoder's fixed length, cut at their quietest moments, each padded.
     */
    /**
     * The decoder's token ids for [pcm], without the start and end tokens.
     * [padded]: the encoder takes one fixed length (an NPU build), so [pcm]
     * is padded with silence to it; the token budget still follows [pcm].
     */
    internal fun decode(encoder: EtRunner, decoder: EtRunner, pcm: FloatArray, padded: Boolean = false): List<Int> {
        return emptyList()
    }

}
