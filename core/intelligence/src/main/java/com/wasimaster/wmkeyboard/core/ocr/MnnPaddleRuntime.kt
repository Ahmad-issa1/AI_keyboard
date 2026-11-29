package com.wasimaster.wmkeyboard.core.ocr

import java.io.File

/**
 * PaddleOCR's two graphs on MNN, for the builds without LiteRT (F-Droid's).
 * MNN arrives with the sticker generator's library (`libwmimagegen`, the
 * `imagegen` gate), whose JNI surface, [ImageGenNative], runs any `.mnn`
 * module on float tensors, so the scanner needs no native code of its own.
 *
 * The graphs are the MNN pair of [PaddleOcrModel], exported with the same
 * NHWC `image` input and `probs` output as the LiteRT pair, so the arrays
 * [PaddleOcrPipeline] fills go through unchanged. MNN computes in float32
 * here, as it does for the stickers: its float16 path misread lines the
 * LiteRT graphs read right (see the data repository's
 * `scripts/export_ppocrv5_mnn.py`).
 *
 * Compiled into every build, unlike the LiteRT bridge: nothing here imports
 * anything of Google's.
 */
internal class MnnPaddleRuntime : PaddleRuntime {

    private var detector = 0L
    private var recognizer = 0L

    override var recognizerSteps: Int = 0
        private set
    override var recognizerClasses: Int = 0
        private set

    override fun open(detector: File, recognizer: File, threads: Int) {
        // Disabled in custom slim build
    }

    override fun detect(input: FloatArray, output: FloatArray) = run(detector, input, DET_SHAPE, output)

    override fun recognize(input: FloatArray, output: FloatArray) = run(recognizer, input, REC_SHAPE, output)

    private fun run(handle: Long, input: FloatArray, shape: IntArray, output: FloatArray) {
        // Disabled in custom slim build
    }

    override fun close() {
        // Disabled in custom slim build
    }

    private companion object {
        const val INPUT = "image"
        const val OUTPUT = "probs"
        val DET_SHAPE = intArrayOf(1, PaddleOcrPipeline.DET_SIDE, PaddleOcrPipeline.DET_SIDE, 3)
        val REC_SHAPE = intArrayOf(1, PaddleOcrPipeline.REC_HEIGHT, PaddleOcrPipeline.REC_WIDTH, 3)
        const val REC_INPUT = PaddleOcrPipeline.REC_HEIGHT * PaddleOcrPipeline.REC_WIDTH * 3
    }
}
