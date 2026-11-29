package com.wasimaster.wmkeyboard.core.imagegen

import android.content.Context
import android.util.Base64
import com.wasimaster.wmkeyboard.config.BuildConfig
import com.wasimaster.wmkeyboard.core.providers.ProviderTypes
import com.wasimaster.wmkeyboard.core.settings.ResolvedProvider
import com.wasimaster.wmkeyboard.core.tools.ToolHttp
import java.io.File
import java.io.IOException
import java.net.URL
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** What an online engine is asked to draw: the same request the phone's model gets, less what only a diffusion loop reads. */
data class OnlineImageRequest(
    /** English, with the style's words: what the phone's model would read. */
    val prompt: String,
    val negative: String = "",
    val seed: Long = 0L,
    val count: Int = 1,
    /** Ask the service for its own filter where it has a switch for one. */
    val safety: Boolean = true,
)

/**
 * The sticker generator's online engines: one REST call (or a submit and a
 * poll) per kind on the [com.wasimaster.wmkeyboard.core.providers.ProviderTool.IMAGE_GEN]
 * list, all through [ToolHttp], so every request is in the network activity
 * log as [NetSource.IMAGE_GEN] and no service's SDK is in the app.
 *
 * Every picture is saved where the phone's model saves its own (a PNG in
 * [ImageGenEngine.OUTPUT_DIR]), at most [MAX_SIDE] pixels a side, and
 * reported with the same [ImageGenEvent]s, so the screen draws, picks and
 * cuts out an online sticker the way it does one from the phone. A service
 * that drew on a transparent background keeps it; the screen then skips the
 * background remover.
 */
object OnlineImageGen {

    /** Big enough for the sticker editor and WhatsApp's 512, small enough to hold four in memory. */
    const val MAX_SIDE = 1024

    /** What every service but the self-hosted ones is asked for: square, at a size they all take. */
    private const val SIZE = 1024

    private const val POLL_MS = 1_500L
    private const val HORDE_POLL_MS = 4_000L
    private const val GIVE_UP_MS = 10 * 60_000L
    private const val TIMEOUT_MS = 180_000

    private val json = Json { ignoreUnknownKeys = true }

    /** A picture as a service handed it back. */
    private sealed interface Drawn {
        class Bytes(val bytes: ByteArray) : Drawn
        class Link(val url: String, val headers: Map<String, String> = emptyMap()) : Drawn

        /** The service's own filter held it back. */
        data object Blocked : Drawn
    }

    /** What a draw function reports as it goes: a picture, or a place in a queue. */
    private class Sink(
        val picture: suspend (Drawn) -> Unit,
        val waiting: suspend (position: Int, seconds: Int) -> Unit,
    )

    /**
     * Draws [request] with [row]: [ImageGenEvent.Waiting] while a queue holds
     * it, one [ImageGenEvent.Image] or [ImageGenEvent.Blocked] per picture as
     * each arrives, then [ImageGenEvent.Done], or [ImageGenEvent.Failed] when
     * nothing could be drawn. Cancelling the collection stops it between
     * requests.
     */
    fun generate(context: Context, row: ResolvedProvider, request: OnlineImageRequest): Flow<ImageGenEvent> = flow {
        val out = File(context.cacheDir, ImageGenEngine.OUTPUT_DIR).apply { mkdirs() }
        var variant = 0
        val started = System.currentTimeMillis()
        val sink = Sink(
            picture = { drawn ->
                val bytes = when (drawn) {
                    is Drawn.Bytes -> drawn.bytes
                    is Drawn.Link -> fetch(drawn)
                    Drawn.Blocked -> null
                }
                val index = variant++
                if (bytes == null) {
                    emit(ImageGenEvent.Blocked(index, request.seed + index))
                } else {
                    val file = File(out, "sticker_${System.currentTimeMillis()}_$index.png")
                    save(bytes, file)
                    emit(ImageGenEvent.Image(index, file, request.seed + index, System.currentTimeMillis() - started))
                }
            },
            waiting = { position, seconds -> emit(ImageGenEvent.Waiting(position, seconds)) },
        )
        try {
            draw(row, request.copy(count = request.count.coerceIn(1, ImageGenEngine.MAX_VARIANTS)), sink)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // Pictures that arrived before the failure stay; only a run with none fails.
            if (variant == 0) {
                emit(ImageGenEvent.Failed(ToolHttp.friendlyMessage(context, e)))
                return@flow
            }
        }
        if (variant == 0) {
            emit(ImageGenEvent.Failed("no picture came back"))
            return@flow
        }
        emit(ImageGenEvent.Done)
    }.flowOn(Dispatchers.IO)

    /** The model a blank model field means for [typeId]; null where the service picks. */
    fun defaultModel(typeId: String): String? = when (typeId) {
        ProviderTypes.OPENAI_IMAGE.id -> "gpt-image-1-mini"
        ProviderTypes.GEMINI_IMAGE.id -> "gemini-2.5-flash-image"
        ProviderTypes.XAI_IMAGE.id -> "grok-imagine-image-2.0"
        ProviderTypes.STABILITY.id -> "core"
        ProviderTypes.BFL.id -> "flux-2-klein-4b"
        ProviderTypes.REPLICATE.id -> "black-forest-labs/flux-schnell"
        ProviderTypes.FAL.id -> "fal-ai/flux/schnell"
        ProviderTypes.TOGETHER.id -> "black-forest-labs/FLUX.1-schnell"
        ProviderTypes.HUGGING_FACE.id -> "stabilityai/stable-diffusion-3-medium-diffusers"
        ProviderTypes.CLOUDFLARE_AI.id -> "@cf/black-forest-labs/flux-1-schnell"
        else -> null
    }

    /** Draws on a transparent background itself, so the background remover has nothing to do. */
    fun transparent(row: ResolvedProvider): Boolean =
        row.typeId == ProviderTypes.OPENAI_IMAGE.id && openAiTransparent(model(row))

    /** Where [row]'s prompt goes, for "Sends your prompt to …". */
    fun host(row: ResolvedProvider): String = runCatching { URL(endpointBase(row)).host }.getOrDefault("")

    private fun model(row: ResolvedProvider): String = row.model.ifBlank { defaultModel(row.typeId).orEmpty() }

    private fun endpointBase(row: ResolvedProvider): String = when (row.typeId) {
        ProviderTypes.POLLINATIONS.id -> if (row.apiKey.isBlank()) POLLINATIONS_FREE else POLLINATIONS
        ProviderTypes.AI_HORDE.id -> HORDE
        ProviderTypes.OPENAI_IMAGE.id -> OPENAI
        ProviderTypes.GEMINI_IMAGE.id -> GEMINI
        ProviderTypes.XAI_IMAGE.id -> XAI
        ProviderTypes.STABILITY.id -> STABILITY
        ProviderTypes.BFL.id -> BFL
        ProviderTypes.RECRAFT.id -> RECRAFT
        ProviderTypes.REPLICATE.id -> REPLICATE
        ProviderTypes.FAL.id -> FAL
        ProviderTypes.TOGETHER.id -> TOGETHER
        ProviderTypes.HUGGING_FACE.id -> HUGGING_FACE
        ProviderTypes.CLOUDFLARE_AI.id -> CLOUDFLARE
        else -> row.url
    }

    /** Whether [probe] has a request for [typeId] that draws nothing: fal has none. */
    fun probes(typeId: String): Boolean = typeId != ProviderTypes.FAL.id && typeId != ProviderTypes.ON_DEVICE_IMAGE.id

    /**
     * The cheapest request [row] answers with its key: a list of models, the
     * account. Nothing is drawn, so nothing is paid for. Throws on a refusal.
     */
    fun probe(row: ResolvedProvider) {
        // Disabled in custom slim build
    }

    private suspend fun draw(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) = when (row.typeId) {
        ProviderTypes.POLLINATIONS.id -> pollinations(row, r, sink)
        ProviderTypes.AI_HORDE.id -> horde(row, r, sink)
        ProviderTypes.OPENAI_IMAGE.id -> openAiShaped(row, r, sink, "$OPENAI/images/generations", official = true)
        ProviderTypes.XAI_IMAGE.id -> openAiShaped(row, r, sink, "$XAI/images/generations", official = false)
        ProviderTypes.OPENAI_COMPATIBLE_IMAGE.id ->
            openAiShaped(row, r, sink, compatibleBase(row.url) + "/images/generations", official = false)
        ProviderTypes.GEMINI_IMAGE.id -> gemini(row, r, sink)
        ProviderTypes.STABILITY.id -> stability(row, r, sink)
        ProviderTypes.BFL.id -> bfl(row, r, sink)
        ProviderTypes.RECRAFT.id -> recraft(row, r, sink)
        ProviderTypes.REPLICATE.id -> replicate(row, r, sink)
        ProviderTypes.FAL.id -> fal(row, r, sink)
        ProviderTypes.TOGETHER.id -> together(row, r, sink)
        ProviderTypes.HUGGING_FACE.id -> huggingFace(row, r, sink)
        ProviderTypes.CLOUDFLARE_AI.id -> cloudflare(row, r, sink)
        ProviderTypes.AUTOMATIC1111.id -> automatic1111(row, r, sink)
        ProviderTypes.COMFYUI.id -> comfy(row, r, sink)
        else -> throw IOException("${row.typeId} does not draw pictures")
    }

    // ---- Free services ---------------------------------------------------

    /**
     * GET, the prompt in the path. Keyless, the old host and the model it
     * picks; with a key, the newer API and the model named, if any. The
     * route stops before the prompt.
     */
    private suspend fun pollinations(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    /**
     * Submit, poll the queue, then fetch. Anonymous is the documented
     * all-zeros key. The negative prompt rides after `###`, which is how
     * the Horde takes one.
     */
    private suspend fun horde(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    private fun hordeHeaders(key: String) = mapOf(
        "apikey" to key.ifBlank { HORDE_ANONYMOUS },
        "Client-Agent" to "WMKeyboard:${BuildConfig.VERSION_NAME}:github.com/WasiMaster/WMKeyboard",
    )

    // ---- OpenAI's shape: OpenAI, xAI, and anything compatible -----------

    private suspend fun openAiShaped(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink, url: String, official: Boolean) {
        // Disabled in custom slim build
    }

    /** GPT Image models that take a transparent background; the 2.x previews are left to draw on their own. */
    private fun openAiTransparent(model: String): Boolean =
        model.startsWith("gpt-image-1") || model.startsWith("gpt-image-2.5")

    // ---- Google ------------------------------------------------------------

    /** One picture per call: the reply's parts carry it as inline data. */
    private suspend fun gemini(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    // ---- Image companies ---------------------------------------------------

    /**
     * Multipart, the picture back as the body. The model field picks the
     * service: `core`, `ultra`, or an SD 3.5 model (`sd3.5-large`), which
     * goes to the `sd3` service by name.
     */
    private suspend fun stability(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    /** Submit, poll the `polling_url` it gives, fetch the signed sample (valid ten minutes). */
    private suspend fun bfl(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    private suspend fun recraft(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    // ---- Hosts of many models ---------------------------------------------

    /**
     * An official model by `owner/name`, any other by `owner/name:version`.
     * Waits up to a minute on the request itself, then polls. Output files
     * need the key to be fetched.
     */
    private suspend fun replicate(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    /** Synchronous `fal.run`, the pictures inline as data URIs. */
    private suspend fun fal(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    private suspend fun together(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    /** Hugging Face's own inference servers: the picture is the body. */
    private suspend fun huggingFace(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    /** Workers AI: FLUX answers JSON with the picture in base64, the SDXL models the picture itself. */
    private suspend fun cloudflare(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    // ---- Servers of your own -----------------------------------------------

    /** `/sdapi/v1/txt2img`, the pictures in base64. A model name switches the server's checkpoint for this call. */
    private suspend fun automatic1111(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    private fun a1111Headers(key: String): Map<String, String> = when {
        key.isBlank() -> emptyMap()
        // --api-auth user:password is HTTP basic; anything else is for a proxy in front.
        ':' in key -> mapOf("Authorization" to "Basic " + Base64.encodeToString(key.toByteArray(), Base64.NO_WRAP))
        else -> mapOf("Authorization" to "Bearer $key")
    }

    /**
     * ComfyUI's API: queue the stock text-to-image graph, poll its history,
     * fetch each output through `/view`. A blank checkpoint is the first the
     * server lists.
     */
    private suspend fun comfy(row: ResolvedProvider, r: OnlineImageRequest, sink: Sink) {
        // Disabled in custom slim build
    }

    /** The graph ComfyUI's own API example queues, with this request's values in it. */
    internal fun comfyGraph(checkpoint: String, prompt: String, negative: String, seed: Long, size: Int, count: Int): JsonObject =
        buildJsonObject {
            fun link(node: String, slot: Int) = buildJsonArray {
                add(JsonPrimitive(node))
                add(JsonPrimitive(slot))
            }
            putJsonObject("3") {
                put("class_type", "KSampler")
                putJsonObject("inputs") {
                    put("seed", seed)
                    put("steps", 20)
                    put("cfg", 7)
                    put("sampler_name", "euler_ancestral")
                    put("scheduler", "normal")
                    put("denoise", 1)
                    put("model", link("4", 0))
                    put("positive", link("6", 0))
                    put("negative", link("7", 0))
                    put("latent_image", link("5", 0))
                }
            }
            putJsonObject("4") {
                put("class_type", "CheckpointLoaderSimple")
                putJsonObject("inputs") { put("ckpt_name", checkpoint) }
            }
            putJsonObject("5") {
                put("class_type", "EmptyLatentImage")
                putJsonObject("inputs") {
                    put("width", size)
                    put("height", size)
                    put("batch_size", count)
                }
            }
            putJsonObject("6") {
                put("class_type", "CLIPTextEncode")
                putJsonObject("inputs") {
                    put("text", prompt)
                    put("clip", link("4", 1))
                }
            }
            putJsonObject("7") {
                put("class_type", "CLIPTextEncode")
                putJsonObject("inputs") {
                    put("text", negative)
                    put("clip", link("4", 1))
                }
            }
            putJsonObject("8") {
                put("class_type", "VAEDecode")
                putJsonObject("inputs") {
                    put("samples", link("3", 0))
                    put("vae", link("4", 2))
                }
            }
            putJsonObject("9") {
                put("class_type", "SaveImage")
                putJsonObject("inputs") {
                    put("filename_prefix", "wmkeyboard")
                    put("images", link("8", 0))
                }
            }
        }

    // ---- Plumbing -------------------------------------------------------------

    /** An OpenAI-style base: the address up to the version, `/v1` added when it has none. */
    internal fun compatibleBase(url: String): String {
        return ""
    }

    private fun bearerOrNone(key: String) = if (key.isBlank()) emptyMap() else mapOf("Authorization" to "Bearer $key")

    /** The route a log row shows: the path of an address we know, nothing of one the user typed. */
    private fun route(url: String, official: Boolean): String? =
        if (official) runCatching { URL(url).path }.getOrNull() else "/images/generations"

    /** A prompt as one path segment: URL-encoded, with spaces as %20 rather than a plus. */
    private fun pathPart(text: String): String = ToolHttp.encode(text).replace("+", "%20")

    private fun fetch(link: Drawn.Link): ByteArray {
        return ByteArray(0)
    }

    private fun dataUri(uri: String): ByteArray = Base64.decode(uri.substringAfter(','), Base64.DEFAULT)

    /** Any format the phone reads, as a PNG at most [MAX_SIDE] a side; transparency survives. */
    private fun save(bytes: ByteArray, file: File) {
        // Disabled in custom slim build
    }

    private fun obj(text: String): JsonObject =
        runCatching { json.parseToJsonElement(text).jsonObject }.getOrElse { throw IOException("the service sent an answer this version cannot read") }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.array(key: String): List<JsonElement> = (this[key] as? JsonArray).orEmpty()

    private const val POLLINATIONS_FREE = "https://image.pollinations.ai"
    private const val POLLINATIONS = "https://gen.pollinations.ai"
    private const val HORDE = "https://aihorde.net/api"
    private const val HORDE_ANONYMOUS = "0000000000"
    private const val HORDE_SIZE = 512
    private const val OPENAI = "https://api.openai.com/v1"
    private const val GEMINI = "https://generativelanguage.googleapis.com/v1"
    private const val XAI = "https://api.x.ai/v1"
    private const val STABILITY = "https://api.stability.ai"
    private const val STABILITY_SEEDS = 4_294_967_294L
    private const val BFL = "https://api.bfl.ai"
    private const val RECRAFT = "https://external.api.recraft.ai"
    private const val REPLICATE = "https://api.replicate.com"
    private const val FAL = "https://fal.run"
    private const val TOGETHER = "https://api.together.ai"
    private const val HUGGING_FACE = "https://router.huggingface.co/hf-inference"
    private const val CLOUDFLARE = "https://api.cloudflare.com/client/v4"

    /** Stable Diffusion 1.5 checkpoints draw at 512; asked for more they repeat the subject. */
    private const val SD15_SIZE = 512
}
