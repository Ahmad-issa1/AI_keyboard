package com.wasimaster.wmkeyboard.core.upscale

import android.content.Context
import com.wasimaster.wmkeyboard.core.imagegen.ImageGenNative
import com.wasimaster.wmkeyboard.core.imagegen.QnnGraph
import com.wasimaster.wmkeyboard.core.localllm.AcceleratorVerdicts
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** What the upscaler is asked to do. Plain values, so it crosses processes in a Bundle. */
data class UpscaleRequest(
    /** A picture file any decoder reads. */
    val input: String,
    /** Where the result goes: PNG when the picture has transparency, JPEG when it has none. */
    val output: String,
    val kind: UpscaleKind,
    /** 2 or 4. */
    val factor: Int,
)

/**
 * The upscaler itself, in the sticker generator's process
 * ([com.wasimaster.wmkeyboard.core.imagegen.ImageGenService]): one network
 * loaded at a time, run a tile at a time so neither the picture's float copy
 * nor the network's working memory ever covers the whole picture. ×4 is two ×2
 * passes. A cancel lands between two tiles.
 *
 * The network runs on MNN's CPU runtime, or on a Snapdragon's NPU when its
 * build for that chip is pinned and downloaded ([UpscaleModels.npuBuild]) and
 * Qualcomm's runtime is already on the phone for another NPU feature: the
 * upscaler never fetches that runtime or asks for its licence on its own. An
 * NPU run that fails falls back to the CPU at once, and the build is not tried
 * again on this phone until the app or the system is updated
 * ([AcceleratorVerdicts], which also catches a run that took the process down).
 *
 * Transparency goes through the network too, as a grey picture of its own
 * after the colour: measured on stickers at ×4, an alpha channel enlarged by
 * plain filtering instead leaves the outline soft (28.6 dB against 36.7 for
 * the same network). The colour under fully transparent pixels is filled in from the
 * visible edge first (see [UpscaleTiles.bleed]), or the network would draw
 * whatever the encoder left there into the sticker's outline.
 */
class UpscaleEngine internal constructor(private val context: Context) : Closeable {

    private var handle = 0L
    private var loadedId: String? = null

    /** NPU builds that failed on this phone; read on this process's first NPU run. */
    private val verdicts = AcceleratorVerdicts(NPU_FAILED_FILE, NPU_ATTEMPT_FILE)

    /** One way of running the network over a whole picture, a ×2 pass at a time. */
    private interface Network {
        /** How many tiles a pass over a [width] by [height] picture takes. */
        fun tiles(width: Int, height: Int): Int

        /** One ×2 pass; [put] gets each tile's result where it belongs. False when cancelled. */
        fun pass(pixels: IntArray, width: Int, height: Int, cancelled: AtomicBoolean, put: (Int, Int, Int, Int, IntArray) -> Unit): Boolean
    }

    /** Something the NPU did wrong, as opposed to the picture or the disk: the CPU takes over. */
    private class NpuFailure(message: String, cause: Throwable? = null) : IOException(message, cause)

    /**
     * Enlarges [request]'s picture into its output file. [progress] gets
     * (tiles done, tiles in all) after each tile; it starts over if the NPU
     * fails partway and the CPU redoes the picture. False when it was cancelled.
     */
    internal fun run(request: UpscaleRequest, cancelled: AtomicBoolean, progress: (Int, Int) -> Unit): Boolean {
        return false
    }

    /** Every pass of [net] over the picture, written to [request]'s output. Leaves [colour] and [alpha] as they were. */
    /** One ×2 pass of [pixels] into a new array, or null when cancelled. */
    private fun pass(
        net: Network,
        pixels: IntArray,
        width: Int,
        height: Int,
        cancelled: AtomicBoolean,
        step: () -> Unit,
    ): IntArray? {
        return null
    }

    /** [UpscaleTiles.pass] on the loaded MNN network, its answer checked for shape. */
    private fun cpuNetwork(net: Long) = object : Network {
        private val outShape = IntArray(4)

        override fun tiles(width: Int, height: Int) = UpscaleTiles.tiles(width, height, UpscaleTiles.side(width, height)).size

        override fun pass(
            pixels: IntArray, width: Int, height: Int, cancelled: AtomicBoolean, put: (Int, Int, Int, Int, IntArray) -> Unit,
        ) = UpscaleTiles.pass(pixels, width, height, network = { input, inSide ->
            val outSide = (inSide - 2 * UpscaleModels.CONTEXT) * UpscaleModels.SCALE
            val result = ImageGenNative.nativeRun(net, arrayOf(input), arrayOf(intArrayOf(1, 3, inSide, inSide)), outShape)
                ?: throw IOException("MNN refused the tile")
            if (outShape[1] != 3 || outShape[2] != outSide || outShape[3] != outSide) {
                throw IOException("the network answered ${outShape.joinToString("×")} for a $inSide tile")
            }
            result
        }, cancelled = { cancelled.get() }, put = put)
    }

    /** [UpscaleTiles.passChannelsLast] on the NPU graph; anything it refuses is an [NpuFailure]. */
    private fun npuNetwork(graph: QnnGraph) = object : Network {
        override fun tiles(width: Int, height: Int) = UpscaleTiles.tiles(width, height, UpscaleModels.TILE).size

        override fun pass(
            pixels: IntArray, width: Int, height: Int, cancelled: AtomicBoolean, put: (Int, Int, Int, Int, IntArray) -> Unit,
        ) = UpscaleTiles.passChannelsLast(pixels, width, height, network = { input ->
            try {
                graph.run(input).first()
            } catch (e: IOException) {
                throw NpuFailure(e.message ?: "the NPU refused the tile", e)
            }
        }, cancelled = { cancelled.get() }, put = put)
    }

    /**
     * [kind]'s NPU graph, loaded, with its failure key, or null to use the
     * CPU: no build for this chip, not downloaded, Qualcomm's runtime not on
     * the phone, or a failure remembered. The QNN runtime is acquired with it.
     */
    private fun npu(kind: UpscaleKind): Pair<QnnGraph, String>? {
        return null
    }

    /** The graph must be what tools/qnn-context makes: one NPU_INPUT square in, twice the tile out, RGB. */
    private fun unload() {
        // Disabled in custom slim build
    }

    override fun close() = unload()

    private companion object {
        const val TAG = "UpscaleEngine"
        const val NPU_FAILED_FILE = "upscale-npu-failed.txt"
        const val NPU_ATTEMPT_FILE = "upscale-npu-attempt.txt"
        const val RGB_MASK = 0x00FFFFFF
        const val PNG_QUALITY = 100
        const val JPEG_QUALITY = 95
    }
}
