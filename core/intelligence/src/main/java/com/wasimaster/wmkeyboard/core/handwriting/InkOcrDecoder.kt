package com.wasimaster.wmkeyboard.core.handwriting

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * The keyboard's own word lists, as the ink reader asks them: the words
 * [reading] could be, best first, after [previousWord]. The handwriting
 * service answers with the suggestion engine's corrections, so the reader
 * leans on the same dictionaries typing does. Null or empty when there is
 * nothing to offer.
 */
fun interface InkLexicon {
    suspend fun candidates(reading: String, previousWord: String?, limit: Int): List<String>?
}

/**
 * Turns what a PaddleOCR recogniser saw in a strip of ink into the texts the
 * panel offers, best first.
 *
 * The recogniser answers, for every few pixels along the strip, how likely
 * each character is (CTC). The plain reading takes the likeliest at each
 * step; handwriting is too loose for that to get many words right on its own
 * (about four in ten on traced English), so each word it reads is weighed
 * against the words the keyboard's dictionaries think it could be
 * ([InkLexicon]): every candidate scores the probability the recogniser
 * gives that exact spelling over the word's steps, summed over every way of
 * lining it up with them (the CTC forward pass), and the likeliest spelling
 * wins. The plain reading competes too, [UNKNOWN_PENALTY] behind, so a name
 * or a word no list holds can still come through. Measured on 192 traced
 * English words: 42% read right plainly, 53% weighed.
 *
 * Three things about the recognisers themselves:
 * - Their character lists hold Latin letters beside every other script's,
 *   and a Cyrillic or Greek letter that looks like a Latin one is often read
 *   as the Latin one (`р` as `p`). [folds] merges each such Latin letter's
 *   probability into its look-alike before anything is read.
 * - Arabic-script recognisers read in the order the letters sit on the
 *   strip, left to right; [rightToLeft] turns each word around, keeping runs
 *   of digits and Latin in their own order, as PaddleOCR's own reader does.
 * - A space is a class of its own, last in the list; it is where one word
 *   ends and the next begins.
 *
 * Pure arithmetic over arrays: InkOcrDecoderTest runs it on the JVM.
 */
internal class InkOcrDecoder(
    /** Class index to text: the CTC blank first, then the character list, then the space. */
    private val charset: List<String>,
    /** Latin letters to read as the script's look-alikes, by their text. */
    folds: Map<String, String> = emptyMap(),
    private val rightToLeft: Boolean = false,
    /** Whether the script has capitals, so a candidate is also tried capitalised and in capitals. */
    private val cased: Boolean = true,
) {

    private val space = charset.lastIndex
    private val index: Map<String, Int> = HashMap<String, Int>().also { map ->
        // First wins: a character listed twice keeps its first class.
        charset.forEachIndexed { i, text -> if (i != 0 && text.isNotEmpty()) map.putIfAbsent(text, i) }
    }
    private val longest = charset.maxOf { it.length }.coerceAtLeast(1)
    private val foldPairs: List<Pair<Int, Int>> = folds.mapNotNull { (from, to) ->
        val f = index[from] ?: return@mapNotNull null
        val t = index[to] ?: return@mapNotNull null
        f to t
    }

    /**
     * The readings of [probs] ([steps] rows of [classes] probabilities), best
     * first, at most [limit]. [previousWord] is the word before the ink, for
     * the lexicon's context. Empty when the recogniser saw nothing.
     */
    suspend fun read(
        probs: FloatArray,
        steps: Int,
        classes: Int,
        lexicon: InkLexicon?,
        previousWord: String?,
        limit: Int,
    ): List<String> {
        return emptyList()
    }

    /** Words listed left to right on the strip, in the order they are read. */
    private fun ordered(words: List<String>): List<String> = if (rightToLeft) words.reversed() else words

    /**
     * [reading]'s spellings, likeliest first: the lexicon's words and the
     * plain reading itself, each scored over steps [from] to [to].
     */
    private fun spellingsOf(word: String): Set<String> =
        if (!cased || word.isEmpty()) {
            setOf(word)
        } else {
            linkedSetOf(word, word.replaceFirstChar { it.uppercaseChar() }, word.uppercase())
        }

    /** The class indices that spell [text], longest listed piece first; null when some part is not listed. */
    fun labels(text: String): IntArray? {
        return null
    }

    /** The plain reading of steps [from] to [to]: runs read once, blanks dropped. */
    /**
     * The words on the strip as step ranges: runs of steps between the
     * spaces the recogniser read, each holding at least one character.
     */
    /** Natural logs of [probs], with each Latin look-alike's probability moved onto its letter. */
    /**
     * log P([labels] | steps [from] to [to]), CTC's forward pass: every way
     * of spreading the labels over the steps, a label held for several steps
     * or separated by blanks, with a blank required between a label and its
     * repeat.
     */
    fun ctc(logp: FloatArray, classes: Int, from: Int, to: Int, labels: IntArray): Double {
        return 0.0
    }

    /** A word as it reads, from the order it sits on the strip in. */
    fun logical(visual: String): String = if (rightToLeft) turn(visual) else visual

    /** A word as it sits on the strip, from the order it reads in. */
    fun visualOf(logical: String): String = if (rightToLeft) turn(logical) else logical

    /**
     * PaddleOCR's own turn for right-to-left recognisers: the word reversed
     * character by character, except that a run of Latin letters, digits and
     * the marks that go with them stays in its own order. Its own inverse.
     */
    private fun turn(text: String): String {
        return ""
    }

    private fun keepsOrder(cp: Int): Boolean =
        cp in 'a'.code..'z'.code || cp in 'A'.code..'Z'.code || cp in '0'.code..'9'.code || cp.toChar() in LTR_MARKS

    companion object {
        /** Words asked of the lexicon for each written word. */
        const val CANDIDATES = 12

        /** Spellings kept per word, for the strip's alternatives. */
        private const val WORD_OPTIONS = 4

        /**
         * How far behind the dictionary's words the plain reading starts,
         * in log probability. Tuned on traced English (2026-10-25): 6 reads
         * 52.6% of words right, never letting the plain reading win 53.1%,
         * 2 only 50.0%.
         */
        private const val UNKNOWN_PENALTY = 6.0

        /** A tie-break toward the lexicon's own order; on its own it moved nothing in the tuning. */
        private const val RANK_WEIGHT = 0.5

        private const val FLOOR = 1e-9f

        // The marks PaddleOCR keeps with a run of Latin or digits when it turns an Arabic line.
        private const val LTR_MARKS = " :*./%+-"

    }
}
