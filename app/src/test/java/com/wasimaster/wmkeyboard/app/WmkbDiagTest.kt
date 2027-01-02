package com.wasimaster.wmkeyboard.app

import com.wasimaster.wmkeyboard.R
import org.junit.Test

class WmkbDiagTest {
    @Test
    fun dumpIndex() {
        val strings = XmlSearchStrings.forApp()
        val index = settingsSearchIndex(strings)
        val roots = RootEntries.map { it.route }
        val clip = index.filter { it.route == "clipboard" }
        val secs = index.filter { it.weight.toString() == "SECTION" }
        throw AssertionError(
            "roots=" + roots.joinToString(",") +
                " secs=" + secs.size +
                " clipN=" + clip.size +
                " homeInIndex=" + index.any { it.titleRes == R.string.home_clipboard_title } +
                " clip=" + clip.joinToString("; ") { it.weight.toString() + "|" + it.title + "|" + it.titleRes },
        )
    }
}
