package com.wasimaster.wmkeyboard.app

import org.junit.Assert.fail
import org.junit.Test

class WmkbDiagTest {
    private val strings = XmlSearchStrings.forApp()
    private val index = settingsSearchIndex(strings)
    private val vocabulary = settingsSearchVocabulary(strings)

    private fun top(q: String, n: Int = 3) = rankSettings(q, index, vocabulary).all.take(n)
        .joinToString("; ") { "${it.route}|${it.weight.name}|${it.title}" }

    @Test
    fun dumpSection() {
        val secs = index.filter { it.weight == EntryWeight.SECTION }
        val clip = secs.filter { it.route == "clipboard" || it.route == "voice" }
        fail("secs=${secs.size} offline=${OfflineBuild.isThisBuild} hub=${clip.joinToString("; ") { "${it.route}|${it.title}|${it.key}" }}")
    }

    @Test
    fun dumpClipboard() = fail("clipboard: " + top("clipboard", 4))

    @Test
    fun dumpVoice() = fail("voice: " + top("voice", 4))

    @Test
    fun dumpRest() = fail(listOf("tenor", "gif", "gifs", "camera", "calendar", "weather", "shazam", "whisper")
        .joinToString(" ~ ") { "$it => " + top(it, 2) })
}
