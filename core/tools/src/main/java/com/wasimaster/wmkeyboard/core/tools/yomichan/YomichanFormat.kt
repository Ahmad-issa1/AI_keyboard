package com.wasimaster.wmkeyboard.core.tools.yomichan

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * The pieces of a Yomichan / Yomitan dictionary (#765) this app reads, and
 * how each is read. The format is the published one: a zip holding
 * `index.json`, numbered `term_bank_N.json`, `term_meta_bank_N.json` and
 * `tag_bank_N.json` files, each a JSON array of rows. Kanji banks are not
 * read: the look-up card is about words.
 */
internal object YomichanFormat {

    /** What `index.json` says about the dictionary. */
    data class Index(
        val title: String,
        val revision: String,
        val format: Int,
        val author: String,
        val attribution: String,
        val sourceLanguage: String,
        val targetLanguage: String,
    )

    /** One `term_bank` row. [glossary] is already plain text, one line per item. */
    data class Term(
        val term: String,
        val reading: String,
        val definitionTags: String,
        val rules: String,
        val score: Int,
        val glossary: List<String>,
        val sequence: Int,
        val termTags: String,
    )

    /** One `term_meta_bank` row: a frequency, a pitch accent or an IPA line for [term]. */
    data class Meta(val term: String, val mode: String, val data: JsonElement)

    /** One `tag_bank` row: the short name a row carries, and what it stands for. */
    data class Tag(val name: String, val category: String, val notes: String)

    val TERM_BANK = Regex("""term_bank_\d+\.json""")
    val META_BANK = Regex("""term_meta_bank_\d+\.json""")
    val TAG_BANK = Regex("""tag_bank_\d+\.json""")
    const val INDEX = "index.json"

    fun index(root: JsonObject): Index? {
        return null
    }

    /**
     * A `term_bank` row, or null for one that is not a term. Format 1 spreads
     * the glossary over the row's remaining items; format 3 keeps it in one
     * array, followed by the sequence number and the term tags.
     */
    fun term(row: JsonElement, format: Int): Term? {
        return null
    }

    fun meta(row: JsonElement): Meta? {
        return null
    }

    private val META_MODES = setOf("freq", "pitch", "ipa")

    fun tag(row: JsonElement): Tag? {
        return null
    }

    /**
     * One glossary item as lines of text. A plain string is itself; a
     * `text` object is its text; `structured-content` is flattened
     * ([StructuredContent]); an image, and a deinflection pointer
     * (`[base, [rules]]`, which says what the word inflects from rather than
     * what it means), have no text to show.
     */
    fun glossaryLines(item: JsonElement): List<String> = when (item) {
        is JsonPrimitive -> listOfNotNull(item.contentOrNull?.trim()?.takeIf { it.isNotEmpty() })
        is JsonObject -> when (item.string("type")) {
            "text" -> listOfNotNull(item.string("text")?.trim()?.takeIf { it.isNotEmpty() })
            "structured-content" -> StructuredContent.lines(item["content"] ?: JsonNull)
            else -> emptyList()
        }
        else -> emptyList()
    }

    /**
     * A `freq` row's figure, for showing: a number, a string, a
     * `{value, displayValue}` object, or any of those under `frequency` beside
     * the `reading` it is for. Null when it is for another reading than [reading].
     */
    fun frequency(data: JsonElement, reading: String): String? {
        return null
    }

    private fun frequencyValue(value: JsonElement): String? = when (value) {
        is JsonPrimitive -> value.contentOrNull?.takeIf { it.isNotBlank() }
        is JsonObject -> value.string("displayValue")?.takeIf { it.isNotBlank() }
            ?: (value["value"] as? JsonPrimitive)?.contentOrNull
        else -> null
    }

    /** A `pitch` row's downstep positions for [reading] (0 = flat), or empty when it is for another reading. */
    fun pitch(data: JsonElement, reading: String): List<Int> {
        return emptyList()
    }

    /** An `ipa` row's transcriptions for [reading]. */
    fun ipa(data: JsonElement, reading: String): List<String> {
        return emptyList()
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonElement.text(): String? = (this as? JsonPrimitive)?.contentOrNull
}

/**
 * Yomitan's structured content, as plain lines. It is HTML-like JSON: a node
 * is a string, an array of nodes, or an object with a `tag` and `content`.
 * Block tags (`div`, `li`, `tr`, `details`…) start a line; `li` gets a bullet;
 * table cells are joined with a bar; ruby keeps its reading in brackets after
 * the base; images and their captions have no text.
 */
internal object StructuredContent {

    private val BLOCK = setOf("div", "p", "ul", "ol", "li", "table", "thead", "tbody", "tfoot", "tr", "details", "summary", "br")
    private val SKIP = setOf("img", "rp")

    fun lines(node: JsonElement): List<String> {
        return emptyList()
    }

    private val SPACES = Regex("""[ \t]{2,}""")

    private fun append(out: StringBuilder, node: JsonElement) {
        // Disabled in custom slim build
    }

    /** `漢字(かんじ)`: the base, then the reading, so the line still reads in one pass. */
}
