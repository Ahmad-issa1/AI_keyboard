package com.wasimaster.wmkeyboard.core.imagegen

import android.content.Context
import android.graphics.Bitmap
import com.wasimaster.wmkeyboard.core.debug.DebugLog
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/** What the generator is asked to draw. Plain values, so it crosses processes in a Bundle. */
data class ImageGenRequest(
    val modelId: String,
    /** English: the screen translates first. */
    val prompt: String,
    val negative: String = "",
    val size: Int = 0,
    val steps: Int = 0,
    /** NaN for the model's own. */
    val guidance: Float = Float.NaN,
    val seed: Long = 0L,
    val variants: Int = 1,
    val safetyFilter: Boolean = true,
    /** Draw on the phone's GPU (MNN's OpenCL or Vulkan backend) rather than its CPU; MNN models only. */
    val gpu: Boolean = false,
)

/** What the generator says while it works. */
sealed interface ImageGenEvent {
    /** The model is being loaded (the first run after the service started or idled out). */
    data object Loading : ImageGenEvent

    /** [variant]'s [step] of [steps] is done; [preview] a rough picture of it, when the model has steps to preview. */
    data class Progress(val variant: Int, val step: Int, val steps: Int, val preview: File?) : ImageGenEvent

    /** A finished picture, as a PNG in the app's cache. */
    data class Image(val variant: Int, val file: File, val seed: Long, val millis: Long) : ImageGenEvent

    /** A picture the safety filter held back, or the whole prompt when [variant] is [ImageGenEngine.PROMPT]. */
    data class Blocked(val variant: Int, val seed: Long) : ImageGenEvent

    data class Failed(val message: String) : ImageGenEvent

    /** An online service's queue holds the request: [position] ahead of it, about [seconds] to go (0 when it did not say). */
    data class Waiting(val position: Int, val seconds: Int) : ImageGenEvent

    data object Done : ImageGenEvent
}

/**
 * The generator itself, in [ImageGenService]'s process. Keeps one model
 * loaded between requests (the first forward after a load costs several
 * times a warm one), caches the encoded prompts, and draws each variant with
 * its own seed. Every network call is a separate native call, so [cancel]
 * stops it within one UNet run.
 */
class ImageGenEngine internal constructor(private val context: Context) : Closeable {

    private class Loaded(val key: String, val spec: ModelSpec, val backend: DiffusionBackend, val tokenizer: ClipTokenizer)

    private var loaded: Loaded? = null
    private var safety: NsfwFilter? = null
    private val textCache = object : LinkedHashMap<String, FloatArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FloatArray>?) = size > TEXT_CACHE
    }

    internal fun generate(request: ImageGenRequest, cancelled: AtomicBoolean, emit: (ImageGenEvent) -> Unit) {
        // Disabled in custom slim build
    }

    private fun encode(model: Loaded, text: String): FloatArray {
        val key = "${model.key}\u0000$text"
        textCache[key]?.let { return it }
        val ids = model.tokenizer.prompt(text, model.spec.pad).ids
        return model.backend.encode(ids).also { textCache[key] = it }
    }

    /** An imported Qualcomm build: its context binaries on this phone's NPU, with the tokenizer beside them. */
    private fun mnn(key: String, id: String, dir: File, gpu: Boolean): Loaded {
        val json = MnnBackend.find(dir, "wmimage.json")?.readText() ?: throw IOException("no wmimage.json in ${dir.name}")
        val spec = ModelSpec.parse(id, json) ?: throw IOException("${dir.name} is not a model this version understands")
        val merges = MnnBackend.find(dir, "merges.txt") ?: throw IOException("no merges.txt in ${dir.name}")
        // The GPU's compiled kernels, one cache file per model, beside the
        // driver's own caches: rebuilt by the next run when the system clears it.
        val cache = if (gpu) File(context.codeCacheDir, "mnn-gpu").apply { mkdirs() }.let { File(it, "$id.cache") } else null
        val backend = MnnBackend(dir, spec, threads(), cache)
        DebugLog.d(TAG, "$id on MNN backend ${backend.backend}")
        return Loaded(key, spec, backend, ClipTokenizer.fromFile(merges))
    }

    private fun safetyFilter(): NsfwFilter? {
        return null
    }

    internal fun unload() {
        // Disabled in custom slim build
    }

    override fun close() {
        // Disabled in custom slim build
    }

    private fun outputDir() = File(context.cacheDir, OUTPUT_DIR)

    companion object {
        private const val TAG = "ImageGenEngine"
        private const val LATENT_SCALE = 8
        private const val TEXT_CACHE = 16
        private const val PREVIEW_EVERY_MS = 700L
        const val MAX_VARIANTS = 4

        /** [ImageGenEvent.Blocked]'s variant when the prompt itself was refused. */
        const val PROMPT = -1

        /** Under the app's cache directory; the screen clears it when it closes. */
        const val OUTPUT_DIR = "imagegen"

        /**
         * MNN threads: the big cores. Phones with eight cores have four fast
         * ones at most; smaller counts are all-big or all-little.
         */
        fun threads(): Int {
        return 0
    }

        /**
         * How many pictures one tap draws by default on this phone: four on a
         * flagship, two mid-range, one on a small phone, from its memory and
         * cores; the NPU draws two (each is 20 steps there).
         */
        fun defaultVariants(context: Context, runtime: ImageRuntime): Int {
        return 0
    }

        internal fun toBitmap(chw: FloatArray, size: Int): Bitmap {
            val plane = size * size
            val pixels = IntArray(plane) { i ->
                val r = (chw[i] * 255f).roundToInt().coerceIn(0, 255)
                val g = (chw[plane + i] * 255f).roundToInt().coerceIn(0, 255)
                val b = (chw[2 * plane + i] * 255f).roundToInt().coerceIn(0, 255)
                (0xff shl 24) or (r shl 16) or (g shl 8) or b
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        }

    }
}
