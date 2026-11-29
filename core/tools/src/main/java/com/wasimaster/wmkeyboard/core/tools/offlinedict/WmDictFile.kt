package com.wasimaster.wmkeyboard.core.tools.offlinedict

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile

/**
 * An installed offline dictionary (`<id>.wmdict`): the data repository's
 * `dictionary/<lang>/<id>.wmdict.gz` inflated, read in place.
 *
 * The file is one line per headword, sorted by the key's UTF-8 bytes, under
 * a few `#` header lines; `scripts/build_dictionary_packs.py` in the data
 * repository writes it and documents the format. A look-up is a binary
 * search over byte offsets, so it reads a few kilobytes of a 15 MB file and
 * never parses the rest.
 */
class WmDictFile private constructor(
    private val raf: RandomAccessFile,
    /** The header's fields: `id`, `name`, `lang`, `license`, `attribution`, `source`. */
    val header: Map<String, String>,
    private val dataStart: Long,
) : Closeable {

    val id: String get() = header["id"].orEmpty()

    /** One line of the file. */
    sealed interface Line

    data class Entry(val word: String, val ipa: String, val senses: List<Sense>) : Line

    /** An inflection ("mice") pointing at the headwords it is a form of ("mouse"). */
    data class Redirect(val targets: List<String>) : Line

    data class Sense(
        val pos: String,
        val definition: String,
        val example: String,
        val synonyms: List<String>,
        val antonyms: List<String>,
    )

    private val length = raf.length()
    private val buffer = ByteArray(BUFFER_SIZE)
    private var bufferStart = -1L
    private var bufferLength = 0

    /** Every line whose key is [key] (already lower case), in file order. */
    fun find(key: String): List<Line> {
        return emptyList()
    }

    /**
     * The headwords of the lines whose key starts with [prefix] (already lower
     * case), in file order, reading at most [limit] lines. Redirects are
     * skipped: their lemma is listed on its own line.
     */
    fun complete(prefix: String, limit: Int): List<String> {
        return emptyList()
    }

    override fun close() = raf.close()

    /** Whether the key of the line at [start] begins with [prefix]. */
    /** The key of the line at [start] against [key], bytewise unsigned, as the build sorted them. */
    companion object {
        const val MAGIC = "#wmdict"
        const val FORMAT_VERSION = 1

        private const val BUFFER_SIZE = 8 * 1024
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val NEWLINE = '\n'.code
        private const val TAB = '\t'.code
        private const val SEP = '\u001f'

        /** Opens [file], or null when it is not a dictionary this build reads. The caller closes it. */
        fun open(file: File): WmDictFile? {
        return null
    }

        /** A line of the file as read; null for one this build cannot make sense of. */
        internal fun parse(line: String): Line? {
        return null
    }

        /** [RandomAccessFile.readLine] reads Latin-1; the header is UTF-8. */
        private fun RandomAccessFile.readUtf8Line(): String? {
        return null
    }
    }
}
