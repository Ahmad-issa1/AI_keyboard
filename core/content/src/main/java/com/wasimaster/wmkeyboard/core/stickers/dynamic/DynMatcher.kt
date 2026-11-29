package com.wasimaster.wmkeyboard.core.stickers.dynamic

/**
 * Which templates suit a message, best first.
 *
 * Four tiers, each of which the user can switch off:
 * 1. [Tier.PHRASE] — the whole message is one of a template's phrases
 *    ("thank you" for a thanks template);
 * 2. [Tier.INSIDE] — one of its phrases appears in the message at word
 *    boundaries ("thank you so much");
 * 3. [Tier.CONCEPT] — the feelings and things the message's emoji and words
 *    point at ("😂" or "lol" for laugh) meet the template's concepts;
 * 4. [Tier.GENERIC] — templates that take any short text.
 *
 * A template is only offered when the message fits it: enough words for its
 * lines and none of them too long or too short (see [TextFit.splitLines]).
 * Within a tier the user's favourites lead; the rest are shuffled by the
 * message, so the same words always get the same row and different words a
 * different one.
 *
 * Built once per change of the templates; a match is a few hash lookups.
 */
class DynMatcher(templates: List<DynTemplate>) {

    enum class Tier { PHRASE, INSIDE, CONCEPT, GENERIC }

    data class Options(
        val tiers: Set<Tier> = Tier.entries.toSet(),
        /** Messages longer than this get nothing (a template's own cap can be lower). */
        val maxWords: Int = DEFAULT_MAX_WORDS,
        val limit: Int = DEFAULT_LIMIT,
        /** Memes too, not only stickers. */
        val memes: Boolean = false,
        /** Templates with photo slots, which need a picture before they can be sent. */
        val photos: Boolean = false,
        val favourites: Set<String> = emptySet(),
        val disabled: Set<String> = emptySet(),
    )

    /** One template the message suits, and the text each of its slots takes. */
    data class Hit(val template: DynTemplate, val tier: Tier, val fill: DynFill)

    private val all = templates
    private val byPhrase = HashMap<String, MutableList<DynTemplate>>()
    private val byConcept = HashMap<String, MutableList<DynTemplate>>()
    private val generic = templates.filter { it.meta.match.generic }
    private val longestPhrase: Int

    init {
        var longest = 0
        for (template in templates) {
            for (phrase in template.phrases) {
                if (phrase.isEmpty()) continue
                byPhrase.getOrPut(phrase) { ArrayList() } += template
                longest = maxOf(longest, phrase.count { it == ' ' } + 1)
            }
            for (concept in template.meta.match.concepts) {
                byConcept.getOrPut(EmojiConcepts.canonical(concept)) { ArrayList() } += template
            }
        }
        longestPhrase = longest
    }

    val isEmpty: Boolean get() = all.isEmpty()

    /**
     * The templates [text] suits under [options], best first. [conceptsOf]
     * adds concepts for a word beyond the built-in cues: the keyboard passes
     * one reading its emoji keyword packs, so "pizza" finds a template tagged
     * with what 🍕 means there.
     */
    fun match(text: String, options: Options, conceptsOf: (String) -> Collection<String> = { emptyList() }): List<Hit> {
        return emptyList()
    }

    companion object {
        const val DEFAULT_MAX_WORDS = 6
        const val DEFAULT_LIMIT = 8

        /**
         * The text each slot of [template] takes from [text], or null when
         * the message does not fit the template's lines.
         *
         * A message with line breaks or `|` in it is split over the slots in
         * order (top text | bottom text); otherwise it all goes into the main
         * slot and the others keep the template's own words.
         */
        fun fillFor(template: DynTemplate, text: String): DynFill? {
        return null
    }

        /** Whether [text] can be laid over [slot]'s lines within their character limits. */
        fun fits(slot: TextSlot, text: String): Boolean {
        return false
    }

        /**
         * [templates] with [favourites] first, each group in an order fixed by
         * [seed]: shuffled, but the same for the same message.
         */
        fun order(templates: List<DynTemplate>, favourites: Set<String>, seed: Int): List<DynTemplate> =
            templates.sortedWith(
                compareBy<DynTemplate> { it.key !in favourites }
                    .thenBy { mix(it.key.hashCode() xor seed) },
            )

        /** A cheap integer mix, so keys that differ by a letter do not sort side by side. */
        private fun mix(value: Int): Int {
        return 0
    }

        private const val SHIFT_A = 16
        private const val SHIFT_B = 13
        private const val MIX_A = -0x7a143595
        private const val MIX_B = -0x3d4d51cb
    }
}

/**
 * What an emoji or a word says about a message, in the concept names
 * templates are tagged with. Built-in and small: the common faces, hearts and
 * party things, plus the words people type instead of them.
 */
object EmojiConcepts {

    /** The concept names, as tagged, for [emoji] (selectors and skin tones ignored). */
    fun of(emoji: String): List<String> = BY_EMOJI[strip(emoji)].orEmpty()

    /** The concepts a typed word points at ("lol" → laugh). */
    fun ofWord(word: String): List<String> = BY_WORD[word].orEmpty()

    /**
     * [concept] in its canonical spelling: lower case, spaces as `_`, and the
     * misspellings published template sets carry ("embarassed",
     * "starstuck", "explossion") folded into the right one.
     */
    fun canonical(concept: String): String {
        return ""
    }

    private fun strip(emoji: String): String = buildString {
        var i = 0
        while (i < emoji.length) {
            val cp = emoji.codePointAt(i)
            i += Character.charCount(cp)
            if (cp == VS15 || cp == VS16 || cp in SKIN_TONES) continue
            appendCodePoint(cp)
        }
    }

    private const val VS15 = 0xFE0E
    private const val VS16 = 0xFE0F
    private val SKIN_TONES = 0x1F3FB..0x1F3FF

    private val ALIASES = mapOf(
        "embarassed" to "embarrassed",
        "starstuck" to "starstruck",
        "explossion" to "explosion",
        "congreatulations" to "congratulations",
        "heart_heart_eyes" to "heart_eyes",
        "hearty_eyes" to "heart_eyes",
        "flower_gift" to "flower",
    )

    private fun table(vararg rows: Pair<String, String>): Map<String, List<String>> {
        return emptyMap()
    }

    private val BY_EMOJI: Map<String, List<String>> = table(
        "😀 😃 😄 😁 🙂" to "grinning",
        "😆 😹" to "laugh",
        "😂 🤣" to "laugh laughing_crying",
        "😊 ☺" to "smiling_blush",
        "🥰" to "hearty_blush heart",
        "😍 😻" to "heart_eyes heart",
        "😘 😚 😙 💋" to "blow_kiss",
        "😉 😜" to "wink",
        "😎" to "cool",
        "🤩 ✨ 🌟 ⭐" to "starstruck awesome",
        "😇" to "angel",
        "😌" to "relieved",
        "🤔 🧐" to "thinking",
        "🙄" to "eye_roll whatever",
        "🤦" to "facepalm",
        "😳 😬" to "embarrassed",
        "😢 😭 😿 💔" to "crying",
        "😞 😔 😟 ☹ 🙁 😕" to "displeasure",
        "😠 😡 🤬 👿" to "anger",
        "😤 😩 😫 😒" to "annoyed",
        "😑 😐 🤷" to "whatever",
        "🤐 🤫 😶" to "quiet",
        "😮‍💨 😪" to "sigh",
        "🥺 🙏" to "pleading_face",
        "🤗 🫂" to "hug",
        "😋 🤤 🍕 🍔 🍩" to "yum",
        "👋" to "waving",
        "❤ ♥ 💖 💗 💓 💞 💕 💘 💝 🧡 💛 💚 💙 🤍 ❣" to "heart",
        "💜" to "purple_heart heart",
        "🎂 🍰 🧁" to "cake birthday",
        "🎈" to "balloon birthday",
        "🎉 🎊 🥳" to "celebration congratulations",
        "👏 🏆 🥇" to "congratulations",
        "🎁" to "gift",
        "🌹" to "rose flower",
        "🌸 🌺 🌻 🌷 💐 🌼" to "flower",
        "☀ 🌞 🌅" to "sun",
        "☕ 🍵" to "coffee",
        "👑" to "crown",
        "💥 🤯" to "explosion",
        "🔥 💯 👍 👌 🙌" to "awesome",
        "🍀 🤞" to "good_luck",
    )

    private val BY_WORD: Map<String, List<String>> = table(
        "lol lmao lmfao rofl haha hahaha hehe hihi" to "laugh",
        "love luv lovely" to "heart",
        "congrats congratulations congratz" to "congratulations celebration",
        "birthday bday hbd" to "birthday",
        "party yay woohoo" to "celebration",
        "sorry" to "displeasure",
        "sad" to "crying",
        "angry mad furious" to "anger",
        "ugh annoying" to "annoyed",
        "coffee tea" to "coffee",
        "morning sunny" to "sun",
        "hug hugs" to "hug",
        "kiss kisses" to "blow_kiss",
        "wow awesome amazing great" to "awesome",
        "cool nice" to "cool",
        "yum yummy delicious hungry" to "yum",
        "bye hi hello hey" to "waving",
        "luck" to "good_luck",
        "hmm" to "thinking",
        "please" to "pleading_face",
        "gift present" to "gift",
        "flowers flower rose" to "flower",
    )
}
