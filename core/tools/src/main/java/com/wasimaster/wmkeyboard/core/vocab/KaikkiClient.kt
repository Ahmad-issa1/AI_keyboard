package com.wasimaster.wmkeyboard.core.vocab

import com.wasimaster.wmkeyboard.core.netlog.NetSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * One word's Wiktionary entry from kaikki.org, the same per-word JSONL the
 * pack builder reads, folded into a [VocabWord] the same way. It is the
 * first place the list editor asks online: the record it gives matches the
 * packs' (senses with quotations, both accents, the family, the etymology,
 * translations), where the free dictionary API gives a few definitions.
 *
 * kaikki is a static site, one file per word; a word it does not have is a
 * plain 404, which [lookup] reports as null.
 */
object KaikkiClient : VocabAutofill.Source {

    private const val USER_AGENT = "WMKeyboard vocabulary (+https://github.com/wasi-master/WMKeyboard)"
    private const val MAX_SENSES_PER_POS = 3
    private const val MAX_RELATED = 12
    private const val MAX_QUOTATIONS = 2
    private const val MAX_TRANSLATIONS_PER_LANGUAGE = 3
    private const val MAX_BYTES = 4L * 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true }

    private val POS_MAP = mapOf(
        "adj" to "adjective", "adv" to "adverb", "intj" to "interjection", "prep" to "preposition",
        "conj" to "conjunction", "det" to "determiner", "pron" to "pronoun", "num" to "numeral",
        "prep_phrase" to "phrase", "adv_phrase" to "phrase",
    )
    private val POS_DROP = setOf("name", "prefix", "suffix", "character", "symbol", "proverb", "infix", "affix")
    private val FORM_SKIP_TAGS = setOf("table-tags", "inflection-template", "class", "canonical", "romanization")
    private val KEPT_TAGS = setOf(
        "transitive", "intransitive", "formal", "informal", "figurative", "archaic", "dated",
        "rare", "slang", "colloquial", "literary", "obsolete", "countable", "uncountable", "reflexive",
    )

    fun url(word: String): String {
        return ""
    }

    /** Blocking; call on an IO dispatcher. Null when kaikki has no page for the word; throws when it could not be asked. */
    override fun lookup(lemma: String, translationCodes: List<String>): VocabWord? =
        lookup(lemma, translationCodes, NetSource.VOCABULARY)

    /** [lookup], logged under [netSource]: the synonym look-up (#321) and the Dictionary tool ask the same page. */
    fun lookup(lemma: String, translationCodes: List<String>, netSource: NetSource): VocabWord? {
        return null
    }

    /** Everything the entries of one page add up to, before it becomes a [VocabWord]. */
    private class Draft(val lemma: String, val translationCodes: List<String>) {
        val pos = ArrayList<String>()
        val senses = ArrayList<VocabSense>()
        val synonyms = LinkedHashSet<String>()
        val antonyms = LinkedHashSet<String>()
        val derived = LinkedHashSet<String>()
        val related = LinkedHashSet<String>()
        val hypernyms = LinkedHashSet<String>()
        val hyponyms = LinkedHashSet<String>()
        val forms = LinkedHashSet<String>()
        val ipa = HashMap<String, String>()
        val audio = HashMap<String, String>()
        var rhymes: String? = null
        var etymology: String? = null
        var hyphenation: List<String> = emptyList()
        var wikipedia: String? = null
        val translations = LinkedHashMap<String, Pair<ArrayList<String>, ArrayList<String>>>()

        fun toWord(): VocabWord? {
        return null
    }
    }

    /** The JSONL page folded into one record, or null when it holds no usable English entry. */
    fun parse(body: String, lemma: String, translationCodes: List<String> = emptyList()): VocabWord? {
        return null
    }

    /** Keyed by accent when the sound names one; an unlabelled sound fills the map only while it is empty. */
    private fun accentOf(tags: List<String>): String? = when {
        tags.any { it in US_TAGS } -> VocabAccent.US.key
        tags.any { it in UK_TAGS } -> VocabAccent.UK.key
        else -> null
    }

    private val US_TAGS = setOf("US", "General-American", "GA")
    private val UK_TAGS = setOf("UK", "Received-Pronunciation", "RP")

    private val ATTESTED = Regex("""[Ff]irst attested (?:in|around|from)\s+(?:the\s+)?(\d{4})""")

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull && it.isString }?.content?.takeIf { it.isNotBlank() }

    private fun JsonObject.arr(key: String): JsonArray =
        (this[key] as? JsonArray) ?: JsonArray(emptyList())

    private fun JsonObject.strings(key: String): List<String> =
        arr(key).mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content?.takeIf { s -> s.isNotBlank() } }

    /** `[{"word": "hate"}, …]` → the words. */
    private fun JsonArray.words(): List<String> =
        mapNotNull { (it as? JsonObject)?.str("word")?.trim()?.takeIf { w -> w.isNotEmpty() } }
}
