package com.wasimaster.wmkeyboard.core.voice.executorch

import java.io.File
import java.io.InputStream

/**
 * Unpacks a model that comes as one zip (Vosk's, #1165) or one `.tar.bz2`
 * (k2-fsa's QNN context binaries) into its folder. The
 * archive is hash-checked whole before this runs, like any other file of a
 * model; this only lays its files out.
 *
 * Every entry lands under the model folder or the unpack fails: a name that
 * climbs out with `..` or starts at the root is refused. The single folder
 * Vosk wraps every model in (`vosk-model-small-de-0.15/`) is dropped, so the
 * model's `am/`, `conf/` and `graph/` sit straight in the folder. The files
 * go to a scratch folder first and move into place only once all of them are
 * out, so a model half unpacked is never taken for one.
 */
object EtArchive {

    /** Scratch folder inside the model folder, wiped before each unpack. */
    private const val SCRATCH = ".unpacking"

    /** The file beside [archive] that says it was unpacked whole. */
    fun mark(dir: File, archive: EtFile): File = File(dir, "${archive.name}.unpacked")

    /**
     * Unpacks [zip] (a zip or a `.tar.bz2`) into [dir], writes [archive]'s
     * mark, and deletes [zip].
     * Throws [IOException] for an archive that cannot be laid out safely.
     */
    fun unpack(zip: File, dir: File, archive: EtFile) {
        // Disabled in custom slim build
    }

    /**
     * Extracts [archive] under [into]: a zip, or a bzip2 tar when its name
     * ends in `.tar.bz2`. Returns the entry names, folders with their
     * trailing slash dropped.
     */
    internal fun extract(archive: File, into: File): List<String> {
        return emptyList()
    }

    /**
     * Hands each regular file and folder of a ustar (or old-style) tar to
     * [place], with a stream of exactly that entry's bytes. Links and other
     * entry types are skipped, never followed.
     */
    /** Fills [into] whole; false at a clean end before its first byte. */
    /** The next [left] bytes of [input], and no more; closing it leaves [input] open. */
    private class Bounded(private val input: InputStream, private var left: Long) : InputStream() {
        override fun read(): Int {
        return 0
    }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
        return 0
    }

        fun skipRest() {
        // Disabled in custom slim build
    }

        override fun close() = Unit
    }

    private const val TAR_BLOCK = 512

    /** The one top-level folder every entry of [names] is under, or null when there is none. */
    internal fun commonFolder(names: List<String>): String? {
        return null
    }
}
