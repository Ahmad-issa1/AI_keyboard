package com.wasimaster.wmkeyboard.core.tools.yomichan

/**
 * Turns an inflected Japanese word back into the forms a dictionary lists
 * (#765): 食べました → 食べる, 行かなかった → 行く, 高くない → 高い.
 *
 * Each rule swaps an ending for another and says what kind of word it leaves
 * behind ([Kind]): a verb class, an i-adjective, or one of the in-between
 * forms that inflect again (the ます stem, the て form). Rules chain: 食べなかった
 * is かった → い (the negative is an adjective), then ない → る (an ichidan
 * verb). A rule only applies to a word of the kind it inflects, so the chain
 * cannot wander through combinations Japanese does not have.
 *
 * A candidate is only a guess: the dictionary confirms it by its own part of
 * speech ([matchesRules]), so 見る from 見た is accepted only where the entry
 * says it is an ichidan verb. Written from the grammar for this project; it
 * shares no code or tables with Yomichan or Yomitan.
 */
object JapaneseDeinflector {

    /** What a word is, as far as inflection goes. */
    enum class Kind {
        /** Ichidan verb (食べる, 見る). */
        V1,

        /** Godan verb (書く, 話す, 買う). */
        V5,

        /** 来る. */
        VK,

        /** する, and a noun that takes する (勉強). */
        VS,

        /** い-adjective (高い), and the forms that inflect like one: ない, たい. */
        ADJ_I,

        /** A polite ます form, which inflects on: ました, ません, ましょう. */
        MASU,

        /** A て form, which takes いる, しまう, おく and the rest. */
        TE,

        /** A form that inflects no further: past, conditional, volitional, imperative. */
        END,
    }

    /** Kinds a dictionary lists words under; the others are never a headword. */
    private val DICTIONARY_KINDS = setOf(Kind.V1, Kind.V5, Kind.VK, Kind.VS, Kind.ADJ_I)

    /**
     * One step back: a word ending in [from], of a kind in [inflects], comes
     * from the word ending in [to], which is of kind [leaves].
     */
    private class Rule(val from: String, val to: String, val inflects: Set<Kind>, val leaves: Kind)

    /**
     * A form the word could have come from. [kinds] is what it must be for the
     * chain to hold; null for the text exactly as it was found, which any
     * entry may match. [steps] is how many rules made it.
     */
    data class Candidate(val text: String, val kinds: Set<Kind>?, val steps: Int)

    private const val MAX_STEPS = 6
    private const val MAX_CANDIDATES = 200

    private val rules: List<Rule> by lazy { buildRules() }

    /**
     * Every form [word] could have come from, itself first, then by fewest
     * steps. Only a candidate whose [Candidate.kinds] the entry matches
     * ([matchesRules]) is a real one.
     */
    fun candidates(word: String): List<Candidate> {
        return emptyList()
    }

    /**
     * Whether an entry whose part-of-speech rules are [entryRules] (Yomichan's
     * `rules` field, space-separated: `v1`, `v5r`, `vs`, `adj-i`…) can be the
     * word [candidate] asks for.
     */
    fun matchesRules(candidate: Candidate, entryRules: String): Boolean {
        return false
    }

    /** The [Kind] a Yomichan rule token stands for, or null for one inflection does not care about. */
    internal fun kindOf(token: String): Kind? = when {
        token.startsWith("v1") -> Kind.V1
        token.startsWith("v5") -> Kind.V5
        token == "vk" -> Kind.VK
        token.startsWith("vs") || token == "vz" -> Kind.VS
        token == "adj-i" -> Kind.ADJ_I
        else -> null
    }

    /** A godan verb's row: its dictionary ending and the stems inflection builds on. */
    private class GodanRow(
        val base: String,
        val i: String,
        val a: String,
        val e: String,
        val o: String,
        val te: String,
        val ta: String,
    )

    private val GODAN = listOf(
        GodanRow("う", "い", "わ", "え", "お", "って", "った"),
        GodanRow("く", "き", "か", "け", "こ", "いて", "いた"),
        GodanRow("ぐ", "ぎ", "が", "げ", "ご", "いで", "いだ"),
        GodanRow("す", "し", "さ", "せ", "そ", "して", "した"),
        GodanRow("つ", "ち", "た", "て", "と", "って", "った"),
        GodanRow("ぬ", "に", "な", "ね", "の", "んで", "んだ"),
        GodanRow("ぶ", "び", "ば", "べ", "ぼ", "んで", "んだ"),
        GodanRow("む", "み", "ま", "め", "も", "んで", "んだ"),
        GodanRow("る", "り", "ら", "れ", "ろ", "って", "った"),
    )

    private fun buildRules(): List<Rule> {
        return emptyList()
    }
}
