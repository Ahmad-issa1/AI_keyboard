package com.wasimaster.wmkeyboard.core.stickers.dynamic

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.OutputStream

/**
 * The `.wmdynstickers` file: a zip holding one pack.
 *
 * ```
 * pack.json              {"format": "wmkeyboard-dynstickers", "version": 1, "pack": {…}}
 * templates/<id>.json    Lottie documents
 * scenes/<id>.json       the builder's sources, when the builder made them
 * fonts/<file>.ttf       fonts the documents name, by family
 * images/<file>          pictures the documents use
 * ```
 *
 * The manifest is [DynPackMeta]. Paths inside it are relative to the zip's
 * root and never leave it; a template whose file is missing is dropped on
 * import rather than failing the pack.
 */
object DynPackFile {

    const val FORMAT = "wmkeyboard-dynstickers"
    const val FORMAT_VERSION = 1
    const val FILE_EXTENSION = "wmdynstickers"
    const val MIME = "application/zip"
    const val MANIFEST = "pack.json"

    /** The feed index format: a list of packs to download. */
    const val FEED_FORMAT = "wmkeyboard-dynstickers-feed"

    @Serializable
    data class Manifest(
        val format: String = FORMAT,
        val version: Int = FORMAT_VERSION,
        val pack: DynPackMeta,
    )

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = false
        explicitNulls = false
        prettyPrint = false
        coerceInputValues = true
    }

    /** The pack a `pack.json` describes, or null when it is not one of ours. */
    fun readManifest(text: String): DynPackMeta? {
        return null
    }

    fun writeManifest(pack: DynPackMeta): String = json.encodeToString(Manifest.serializer(), Manifest(pack = pack))

    /** Whether [text] looks like our manifest, cheaply, for routing a picked file. */
    fun isManifest(text: String): Boolean = text.contains("\"$FORMAT\"")

    /**
     * Writes the pack in [dir] (laid out as above) to [out] as a zip. Only the
     * files the manifest names are written, so nothing else in the directory
     * (a staged download, the editor's scratch) leaves the device.
     */
    fun write(dir: File, pack: DynPackMeta, out: OutputStream) {
        // Disabled in custom slim build
    }

    /** `images/…` files in [dir], as entry names. */
    private fun imagesOf(dir: File): List<String> =
        File(dir, IMAGES_DIR).listFiles().orEmpty().filter { it.isFile }.map { "$IMAGES_DIR/${it.name}" }

    /**
     * [path] inside [dir], or null when it would land outside it: a manifest
     * is untrusted, and `../` must not reach the rest of the app's files.
     */
    fun resolve(dir: File, path: String): File? {
        return null
    }

    const val TEMPLATES_DIR = "templates"
    const val SCENES_DIR = "scenes"
    const val FONTS_DIR = "fonts"
    const val IMAGES_DIR = "images"
}

/**
 * The font list template feeds ship beside their fonts: an Android-style
 * `fonts.xml` `familyset`, mapping family names to files.
 *
 * ```
 * <familyset><family name="DynaPuff"><font weight="400" style="normal">DynaPuff-Black.ttf</font></family></familyset>
 * ```
 *
 * Read with patterns rather than an XML parser: the file is tiny, and this
 * way it reads the same in a unit test as on a phone.
 */
object FontsXml {

    /** Family name → font file names, in document order. */
    fun parse(text: String): Map<String, List<String>> {
        return emptyMap()
    }

    private val FAMILY = Regex("<family[^>]*\\bname=\"([^\"]*)\"[^>]*>(.*?)</family>", RegexOption.DOT_MATCHES_ALL)
    private val FONT = Regex("<font[^>]*>([^<]*)</font>")
}

/**
 * A feed link's index: where a pack (or several) is downloaded from.
 *
 * Two shapes are read. Ours, `{"format": "wmkeyboard-dynstickers-feed",
 * "name": …, "packs": [{"id", "name", "url", "version", "sha256", "size"}]}`,
 * points at `.wmdynstickers` files. The other is the manifest some template
 * sets are published with: `base_download_url` plus `packs[]` of zips
 * (`download_urls`, `md5_checksum`, `size`, `label`), one holding the
 * documents and one the fonts; its zips are assembled into a single pack.
 */
object TemplateFeed {

    /** One file to download. [checksum] is hex; [algorithm] "SHA-256" or "MD5", or null when unpinned. */
    data class Download(
        val url: String,
        val name: String,
        val label: String,
        val checksum: String?,
        val algorithm: String?,
        val size: Long,
    )

    /** What a feed index lists. [assembled] means every download is a part of one pack, not a pack each. */
    data class Index(
        val name: String,
        val version: String,
        val downloads: List<Download>,
        val assembled: Boolean,
    )

    fun parse(text: String, indexUrl: String): Index? =
        runCatching { parseOrThrow(text, indexUrl) }.getOrNull()?.takeIf { it.downloads.isNotEmpty() }

    private fun parseOrThrow(text: String, indexUrl: String): Index? {
        return null
    }

    /**
     * [path] against [base], https only. A feed is untrusted, so a link that
     * would download over plain http, or from a `file:`/`content:` address,
     * is dropped.
     */
    fun resolveUrl(base: String, path: String): String? {
        return null
    }

    private fun kotlinx.serialization.json.JsonObject.str(key: String): String? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content

    private fun kotlinx.serialization.json.JsonObject.long(key: String): Long =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toLongOrNull() ?: 0L
}
