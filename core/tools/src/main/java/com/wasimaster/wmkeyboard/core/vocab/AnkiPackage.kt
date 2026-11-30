package com.wasimaster.wmkeyboard.core.vocab

import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Reads the notes out of an Anki deck (`.apkg`) or collection (`.colpkg`).
 *
 * Both are zips around an SQLite collection, in one of three spellings:
 * `collection.anki21b` (Anki 2.1.50+, zstd-compressed, schema 18),
 * `collection.anki21` (2.1.x "support older versions" exports) and
 * `collection.anki2` (2.0). A modern export also carries an `anki2` that
 * holds one placeholder note telling old clients to update, so the newest
 * spelling present wins and the placeholder is never read when a real
 * collection is there. Media entries are skipped without being written.
 *
 * Field names come from the `fields` table on schema 18 and from the `col`
 * row's `models` JSON before it. Anki declares its name columns with a
 * `unicase` collation that only Anki registers; every query here that
 * touches such a table says `NOT INDEXED` so SQLite never needs it.
 */
object AnkiPackage {

    /** Inflated collection size past which the deck is refused. */
    const val MAX_COLLECTION_BYTES = 256L * 1024 * 1024

    private val ENTRY_RANK = mapOf("collection.anki21b" to 3, "collection.anki21" to 2, "collection.anki2" to 1)

    private val json = Json { ignoreUnknownKeys = true }

    class TooLargeException : IOException("Anki collection too large")

    /** [templates] is each note type's card templates run together, for what they say ([FlashcardImport.statedLanguages]). */
    data class Deck(
        val name: String?,
        val notes: List<FlashcardImport.AnkiNote>,
        val fieldNames: Map<Long, List<String>>,
        val templates: Map<Long, String> = emptyMap(),
    )

    /** Whether [head] is a zip's local-file header, as every Anki export starts. */
    fun isZip(head: ByteArray): Boolean =
        head.size >= 4 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() &&
            head[2].toInt() == 3 && head[3].toInt() == 4

    /**
     * Unpacks the best collection in [stream] to [scratch] and reads it.
     * Returns null when the zip holds no Anki collection. [scratch] is
     * deleted before returning.
     */
    fun read(stream: InputStream, scratch: File): Deck? {
        return null
    }

    /** Writes the newest collection spelling to [target]; returns its rank, or null for none. */
    /**
     * The templates on schema 18. Each is a protobuf message holding its two
     * sides as plain UTF-8, so the text in it can be searched as it is.
     */
    /** The deck most cards sit in, by its last path component; null when that is "Default". */
}
