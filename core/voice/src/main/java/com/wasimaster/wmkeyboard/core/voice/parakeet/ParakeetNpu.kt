package com.wasimaster.wmkeyboard.core.voice.parakeet

import com.wasimaster.wmkeyboard.core.voice.executorch.EtModel
import com.wasimaster.wmkeyboard.core.voice.executorch.EtRunner
import com.wasimaster.wmkeyboard.core.voice.executorch.MethodShape
import com.wasimaster.wmkeyboard.core.voice.executorch.Tensor
import java.io.File

/**
 * Parakeet on an NPU through ExecuTorch's own delegate ([EtModel.etNpu]):
 * two programs, the encoder compiled for the chip and for one clip length
 * ([EtModel.npuSeconds]), and the CPU parts every chip shares (preprocessor,
 * decoder step, joint, constants). A clip is padded with silence to the
 * encoder's length, which has no padding mask; a longer one is cut at its
 * quietest moments, and a clip goes to the shortest bucket on the device
 * that holds it, as [QnnSpeech] does for sherpa-onnx's builds. On
 * [EtNative.dispatcher] only; [EtNpu.orCpuTwin] around every call.
 */
internal object ParakeetNpu {

    /** The encoder method for the CPU program's methods, the one the decoding walks. */
    private class Split(private val cpu: EtRunner, private val encoder: EtRunner) : EtRunner {
        override fun shape(method: String): MethodShape? =
            if (method == ENCODER) encoder.shape(FORWARD) else cpu.shape(method)

        override fun run(method: String, inputs: List<Tensor>): List<Tensor> =
            if (method == ENCODER) encoder.run(FORWARD, inputs) else cpu.run(method, inputs)
    }

    private const val ENCODER = "encoder"
    private const val FORWARD = "forward"

    /** The bucket whose programs are open, so a stream stays on it while the clip fits. */
    private var openModel: EtModel? = null

    fun warm(filesDir: File, model: EtModel) {
        // Disabled in custom slim build
    }

    /** The first [count] samples of [pcm] as text, piece by piece when longer than the longest bucket. */
    fun transcribe(filesDir: File, model: EtModel, pcm: FloatArray, count: Int): String {
        return ""
    }

    /** [model] and the other buckets of it on the device (same chip, same delegate), shortest first. */
    /**
     * Token ids for [piece], padded with silence to [samples]: the CPU
     * preprocessor over the whole bucket, the NPU encoder over its fixed
     * frames, then the same greedy TDT walk as the CPU build, over every
     * frame (the silence at the end costs a joint call a frame and writes
     * nothing). Pure arithmetic on [runner], for a test.
     */
    internal fun decode(runner: EtRunner, piece: FloatArray, samples: Int, blank: Int): List<Int> {
        return emptyList()
    }

    /**
     * [mel] (`[1, bins, n]`) as exactly [frames] frames: the export makes the
     * two the same, so this only guards a preprocessor that rounds a frame
     * differently, cutting or zero-padding the end.
     */
    internal fun fit(mel: Tensor, frames: Int): Tensor {
        val bins = mel.shape[1].toInt()
        val have = mel.shape[2].toInt()
        if (have == frames) return mel
        val src = mel.floats
        val out = FloatArray(bins * frames)
        val keep = minOf(have, frames)
        for (b in 0 until bins) System.arraycopy(src, b * have, out, b * frames, keep)
        return Tensor(longArrayOf(1, bins.toLong(), frames.toLong()), out)
    }

    private const val DEFAULT_BLANK = 8192
}
