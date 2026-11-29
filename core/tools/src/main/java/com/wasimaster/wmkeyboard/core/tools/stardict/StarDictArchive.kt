package com.wasimaster.wmkeyboard.core.tools.stardict

import java.io.File
import java.io.IOException

/**
 * Gets a StarDict book's files out of whatever it was shipped in: a `.zip`, a `.tar`,
 * or a `.tar.gz` or `.tar.bz2`. Only the book's own files come out, flat, whatever
 * folder they were in, so a name in an archive can't reach outside [unpack]'s folder.
 * No Android classes, so it runs in the JVM tests.
 */
object StarDictArchive {

    /** Past this, unpacked, the archive is not a dictionary but a mistake (or a bomb). */
    const val MAX_UNPACKED_BYTES = 4L * 1024 * 1024 * 1024

    private const val TAR_BLOCK = 512
    private const val TAR_MAGIC_AT = 257
    private const val TAR_SIZE_AT = 124
    private const val TAR_SIZE_LEN = 12
    private const val TAR_TYPE_AT = 156
    private const val TAR_NAME_LEN = 100
    private const val TAR_PREFIX_AT = 345
    private const val TAR_PREFIX_LEN = 155
    private const val LONG_NAME_TYPE = 'L'
    private const val PAX_TYPE = 'x'
    private const val PAX_GLOBAL_TYPE = 'g'
    private const val MAX_LONG_NAME = 64 * 1024

    private val BOOK_SUFFIXES = listOf(".ifo", ".idx", ".idx.gz", ".idx.dz", ".dict", ".dict.dz", ".syn", ".syn.gz", ".syn.dz")

    /** Whether [name] is one of a book's files, by its last path segment. */
    fun isBookFile(name: String): Boolean {
        return false
    }

    /** Whether these names hold a whole book: an `.ifo`, an index and a body. */
    fun holdsBook(names: Collection<String>): Boolean {
        return false
    }

    /** Whether [name] says it is a tar, as the books that aren't zips are shipped. */
    fun isTarName(name: String): Boolean {
        return false
    }

    /** Unpacks [archive]'s book files into [into]; returns their names. Reads the format from its first bytes. */
    @Throws(IOException::class)
    fun unpack(archive: File, into: File): List<String> {
        return emptyList()
    }

    /** Copies up to [length] bytes, or to the stream's end when that is [Long.MAX_VALUE]; fails past [allowance]. */
}
