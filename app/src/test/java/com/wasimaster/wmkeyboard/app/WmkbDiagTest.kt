package com.wasimaster.wmkeyboard.app

import org.junit.Test

class WmkbDiagTest {
    @Test
    fun dumpIndex() {
        val strings = XmlSearchStrings.forApp()
        val index = settingsSearchIndex(strings)
        val vocabulary = settingsSearchVocabulary(strings)
        fun top(q: String, n: Int) = rankSettings(q, index, vocabulary).all.take(n)
            .joinToString("; ") { it.route + "|" + it.weight + "|" + it.title }
        val secs = index.filter { it.weight.toString() == "SECTION" }
        val hub = secs.filter { it.route == "clipboard" || it.route == "voice" }
            .joinToString("; ") { it.route + "|" + it.title + "|" + it.key }
        throw AssertionError(
            "secs=" + secs.size + " hub=" + hub +
                " clip=" + top("clipboard", 4) +
                " voice=" + top("voice", 3) +
                " gif=" + top("gif", 2) +
                " whisper=" + top("whisper", 2),
        )
    }
}
