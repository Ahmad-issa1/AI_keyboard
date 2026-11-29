package com.wasimaster.wmkeyboard.core.handwriting

import android.content.Context
import com.wasimaster.wmkeyboard.core.util.runCancellable
import kotlinx.coroutines.withContext

/**
 * How much disk a recognition model will take, worked out before it is
 * fetched.
 *
 * ML Kit's own API says nothing about model sizes — `RemoteModelManager`
 * hands back a Task and no numbers — but the digital-ink library ships the
 * figures as assets, and the resource merger drops them at the root of ours:
 *
 *  - `packmapping.pb` maps each of its 725 language tags to the two or three
 *    packs that tag needs (a recogniser spec, a TFLite recogniser, and for
 *    most languages a compact FST language model).
 *  - `manifest.json` lists all 808 packs with a download URL, a compressed
 *    size and an installed size.
 *
 * Between them the panel can say "9.1 MB of 24.6 MB" instead of spinning an
 * indeterminate ring. The numbers are real and vary a lot — Bengali installs
 * 24.6 MB, English (US) 25.8 MB, Chinese 7.9 MB — so this is also what the
 * "needs a download of about N" copy is built from.
 */
object HandwritingModelSizes {

    private const val PACK_MAPPING_ASSET = "packmapping.pb"
    private const val MANIFEST_ASSET = "manifest.json"

    /** The repeated entry at the top level of `packmapping.pb`. */
    private const val ENTRY_FIELD = 1

    /** Field numbers inside one entry: the tag, then the packs it needs. */
    private const val TAG_FIELD = 1
    private val PACK_FIELDS = 5..7

    /** Length-delimited: the only wire type either file's protos use. */
    private const val WIRE_LENGTH_DELIMITED = 2L

    /** Tag to installed size. Small, and a download asks for it repeatedly. */
    private val cache = mutableMapOf<String, Long>()

    @Volatile
    private var manifestCache: Map<String, InkPack>? = null

    @Volatile
    private var mappingCache: Map<String, Set<String>>? = null

    /**
     * Bytes [tag]'s model occupies once installed, or 0 when ML Kit ships no
     * figures for it — an unknown size is reported as unknown rather than
     * guessed, and the panel falls back to counting megabytes without a bar.
     *
     * Slightly pessimistic where a language shares a pack with one already on
     * the device: every Latin script reuses the same 4.0 MB recogniser, so a
     * second Latin language downloads less than this says. Overstating the
     * remaining work is the safe direction for a progress bar.
     */
    suspend fun installedBytes(context: Context, tag: String): Long {
        return 0L
    }

    /**
     * The packs [tag]'s model is made of, with where ML Kit fetches each one;
     * empty when the mapping does not list the tag, or the two assets are not
     * here yet (Play, before the module). Blocking: call it off the main thread.
     */
    internal fun packs(context: Context, tag: String): List<InkPack> {
        return emptyList()
    }

    /** Every pack ML Kit can fetch, by name. Blocking. */
    internal fun manifest(context: Context): Map<String, InkPack> {
        return emptyMap()
    }

    /** Every tag the mapping lists, with the pack names it needs. Blocking. */
    internal fun packMapping(context: Context): Map<String, Set<String>> {
        return emptyMap()
    }

    /** One entry's tag and packs, or null when it names no tag. */
    /** One pack object, or null when it lacks what a fetch needs. */
    /** A length-delimited field: its number and where its bytes sit. */
    private data class Span(val field: Int, val from: Int, val until: Int)

    /**
     * Just enough protobuf to walk these two files: every field in them is
     * length-delimited, so anything else means the format has moved on and
     * the caller should fall back to not knowing the size.
     */
    private class ProtoCursor(
        private val data: ByteArray,
        private var offset: Int = 0,
        private val end: Int = data.size,
    ) {
        val exhausted: Boolean get() = offset >= end

        fun nextLengthDelimited(): Span? {
        return null
    }

        private companion object {
            const val WIRE_BITS = 7L
            const val FIELD_SHIFT = 3
            const val BYTE_MASK = 0xFFL
            const val PAYLOAD_MASK = 0x7FL
            const val CONTINUATION_MASK = 0x80L
            const val VARINT_BITS = 7
            const val MAX_SHIFT = 63
        }
    }
}

/**
 * One file ML Kit fetches for a model, as its shipped `manifest.json` lists
 * it. [compressedSize] and [sha1] describe the file on the wire, which is
 * what an import is checked against.
 */
internal data class InkPack(
    val name: String,
    val url: String,
    val compressedSize: Long,
    val installedSize: Long,
    val sha1: String,
) {
    /** The name the file is published under, and so the name a browser saves it as. */
    val fileName: String get() = url.substringAfterLast('/')
}
