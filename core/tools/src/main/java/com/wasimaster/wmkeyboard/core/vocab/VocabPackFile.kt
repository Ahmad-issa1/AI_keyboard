package com.wasimaster.wmkeyboard.core.vocab

import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class VocabEnvelope(
    val format: String = "",
    val version: Int = 0,
    val appVersion: Int = 0,
    val appVersionName: String = "",
    val pack: VocabPackMeta = VocabPackMeta(),
    val words: List<VocabWord> = emptyList(),
)

/**
 * The `.wmvocab.json` file: a vocabulary pack, as the data repository hosts
 * it (gzipped) and as the app exports a list the user made.
 *
 * ```json
 * {
 *   "format": "wmkeyboard-vocab",
 *   "version": 1,
 *   "appVersion": 41,
 *   "appVersionName": "1.4.0",
 *   "pack": { "id": "ws1", "name": "Word Smart 1", "langId": "en", … },
 *   "words": [ { "word": "abhor", "pos": ["verb"], "senses": [ … ] } ]
 * }
 * ```
 *
 * Same versioned envelope as `SnippetFile`: `format` is the one strict check,
 * unknown keys are ignored so a newer pack still reads, and bad rows are
 * repaired rather than refused. Lemmas are lowercased and trimmed on the way
 * in because the trigger index keys on them exactly.
 */
object VocabPackFile {

    const val FORMAT = "wmkeyboard-vocab"

    /** Documentary; nothing reads it. Additive fields never bump it. */
    const val VERSION = 1

    const val FILE_EXTENSION = "wmvocab.json"

    /** Plain JSON so file managers and chat apps offer the file at all. */
    const val MIME_TYPE = "application/json"

    /** Permissive on purpose; the format tag inside is the real check. */
    val IMPORT_MIME_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream", "application/gzip")

    /** Inflated size past which a file is a dump, not a pack. */
    const val MAX_BYTES = 8L * 1024 * 1024

    /** A study list past this is a dictionary; the index would drown. */
    const val MAX_WORDS = 5_000

    private const val GZIP_MAGIC_1 = 0x1f
    private const val GZIP_MAGIC_2 = 0x8b

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = false
    }

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = false
        prettyPrint = true
    }

    fun fileName(meta: VocabPackMeta): String {
        return ""
    }

    /** Writes a pack in the app's own hand, pretty-printed for a human to read. */
    fun encode(pack: VocabPack, appVersion: Int, appVersionName: String): String =
        prettyJson.encodeToString(
            VocabEnvelope(
                format = FORMAT,
                version = VERSION,
                appVersion = appVersion,
                appVersionName = appVersionName,
                pack = pack.meta,
                words = pack.words,
            ),
        )

    /** Parses [text], or returns null when it is not a vocabulary pack at all. */
    fun decode(text: String): VocabPack? {
        return null
    }

    /**
     * Parses a pack from [stream], inflating it first when the bytes are
     * gzip — the hosted packs are, a file the app exported is not, and the
     * reader should not care which it was handed. Reads at most [MAX_BYTES].
     */
    fun decode(stream: InputStream): VocabPack? {
        return null
    }

    /** The lemma as the index keys it: trimmed, lowercased, single-spaced. */
    fun normalizeLemma(raw: String): String? {
        return null
    }

    private const val MAX_LEMMA_LENGTH = 64
}
