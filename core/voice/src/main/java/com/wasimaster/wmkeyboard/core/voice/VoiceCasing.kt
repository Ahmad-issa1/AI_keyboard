package com.wasimaster.wmkeyboard.core.voice

import com.wasimaster.wmkeyboard.core.script.ScriptRegistry

/**
 * The capital the recognizer puts on every utterance, judged against where
 * the words are going.
 *
 * A recognizer formats each utterance on its own: it cannot see the field, so
 * the first word of every phrase arrives capitalized as if it opened a
 * sentence. Under an open microphone a pause is not a full stop, and the
 * phrase after it lands mid-sentence, after a comma, or after the word the
 * user just typed by hand (issue #182). The keyboard knows what the caret
 * follows, so it takes that capital back when the place does not call for
 * one.
 *
 * "Where the caret sits" is read here from the text in front of it
 * ([startsSentence]) rather than from the shift key's own rule. The two are
 * not the same question. A field that never asks for sentence capitals — a
 * plain `inputType="text"`, a terminal's null field — leaves the shift key
 * alone, and so does the Automatic capitals setting when it is off; none of
 * that makes the empty field the caret is sitting in any less the start of a
 * sentence. Deciding it by the shift rule lowered the first word of a
 * dictation into an empty field in most apps on the device.
 *
 * Only the recognizer's *automatic* capital is in question, which is the one
 * on the first word alone. A word that is a capital in its own right is left
 * as it is: the pronoun I and its contractions, and anything with a second
 * capital inside it (NASA, McKinsey, iPhone is never the case since its first
 * letter is small). A name at the start of a phrase cannot be told from a
 * sentence capital and goes with the rule; the shift key is the fix, as it is
 * for a typed name.
 */
object VoiceCasing {

    /**
     * How much text before the caret [startsSentence] wants to see: a
     * terminator, whatever closed the quote or bracket in front of it, and
     * the space the last utterance left behind — `said."' ` is seven.
     */
    const val CONTEXT_CHARS = 8

    /**
     * [text] with its opening capital lowered unless [sentenceStart] says the
     * caret sits where a sentence begins, and with every *later* sentence in
     * it opened with a capital.
     *
     * With [raise], a phrase that does open a sentence gets the capital the
     * recognizer left off. Whisper and the system recognizer capitalize every
     * utterance, but Vosk, Sherpa and a third-party recognizer that formats
     * nothing hand over lower case, and the phrase after a dictated full stop
     * then went in as "Done. and then".
     */
    fun apply(text: String, sentenceStart: Boolean, raise: Boolean = true, everyWord: Boolean = false): String =
        if (everyWord) raisedWords(text) else capitalizeInnerSentences(openingCase(text, sentenceStart, raise))

    /**
     * [text] with every word opened with a capital, for Capitalize every word
     * (#1534): what the shift key does for each typed word in that mode, so a
     * dictated "new york city" lands as "New York City" too. Only a small first
     * letter is raised, behind any opening quote or bracket, and not in a word
     * spelled with a capital further in (iPhone); the rest of each word is the
     * recognizer's to case.
     */
    private fun raisedWords(text: String): String {
        return ""
    }

    /** Whether the word starting at [start] has a capital after its first letter. */
    /** [text] with only its opening capital judged against [sentenceStart]. */
    private fun openingCase(text: String, sentenceStart: Boolean, raise: Boolean): String {
        return ""
    }

    /**
     * [text] with its first letter raised, unless the first word is spelled
     * with a capital further in (iPhone, eBay) and so is cased on purpose.
     */
    /**
     * [text] with the first letter of every sentence after the first raised.
     *
     * The recognizer capitalizes the utterance it was given and nothing
     * inside it, so "hello period how are you" came back as "hello. how are
     * you" — a full stop the user dictated, with the next sentence in lower
     * case. The same holds for any recognizer that punctuates a long phrase
     * by itself. Only the opening letter of each sentence is touched; the
     * rest of the words are the recognizer's to case.
     *
     * A full stop that is part of an abbreviation is not a sentence end:
     * "e.g." and "a.m." would otherwise raise the word after them. The test
     * is the length of the letter run in front of the stop — one letter is an
     * initial, more is a word — which is what separates "e.g. this" from
     * "ready. this". The other terminators (? ! …) need no such guard.
     */
    private fun capitalizeInnerSentences(text: String): String {
        return ""
    }

    /** Whether the full stop at [at] closes an initial rather than a sentence. */
    /**
     * Whether a phrase landing at the caret opens a sentence, judged from
     * [before] — the last [CONTEXT_CHARS] characters in front of it, or fewer
     * when the field holds fewer.
     *
     * Nothing in front of the caret is the plainest sentence start there is,
     * and so is a line of its own. Otherwise the last thing written has to
     * have ended a sentence: a full stop in whatever script wrote it, behind
     * whatever closed the quote or the bracket.
     */
    fun startsSentence(before: CharSequence?): Boolean {
        return false
    }

    /** "I", or a contraction of it: I'm, I'll, I've, I'd, with either apostrophe. */
    private fun isPronounI(word: String): Boolean =
        word == "I" || (word.length > 1 && word[0] == 'I' && (word[1] == '\'' || word[1] == '’'))

    /**
     * What ends a sentence: every script's own full stop — `।` for Bengali,
     * `。` for Japanese, `։` for Armenian — taken from where they are already
     * declared for the key beside the spacebar, plus the marks no script
     * calls its own.
     */
    private val TERMINATORS: Set<Char> = buildSet {
        ScriptRegistry.all.forEach { def -> def.fullStop.lastOrNull()?.let { add(it) } }
        addAll(listOf('!', '?', '…', '！', '？'))
    }

    /** Opens a quote or a bracket, and so can stand in front of a word's first letter. */
    private val OPENERS = setOf('"', '\'', '“', '‘', '«', '‹', '(', '[', '{', '¿', '¡')

    /** Closes a quote or a bracket, and so can stand between the terminator and the caret. */
    private val CLOSERS = setOf('"', '\'', '”', '’', '»', '›', ')', ']', '}')
}
