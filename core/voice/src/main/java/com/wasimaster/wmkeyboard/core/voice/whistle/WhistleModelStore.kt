package com.wasimaster.wmkeyboard.core.voice.whistle

import com.wasimaster.wmkeyboard.core.download.FileDownloader
import java.io.File

/**
 * Where the one Whistle model lives: `filesDir/whistle/whistle.cact`, apart
 * from Whisper's `filesDir/whisper/` so neither engine's cleanup can touch the
 * other's files.
 */
object WhistleModelStore {
    const val MODEL_FILE_NAME = "whistle.cact"
    const val MODEL_BYTES = 16_919_407L
    const val MODEL_SHA256 = "b6e02f048568ac5d01a2042556c658061e699acbc0aa2a1439f52f3d461dffeb"

    /** Pinned to a revision, so the file behind the URL cannot change under [MODEL_SHA256]. */
    const val MODEL_URL =
        "https://huggingface.co/Cactus-Compute/whistle/resolve/b358ddadd89b7a713b5aa131f23032d3cca1b251/whistle.cact"

    fun rootDir(filesDir: File): File = File(filesDir, "whistle")
    fun modelFile(filesDir: File): File = File(rootDir(filesDir), MODEL_FILE_NAME)
    fun partialFile(filesDir: File): File = File(rootDir(filesDir), "$MODEL_FILE_NAME.part")

    /** The finished file is in place. Cheap: the hash was checked before it was moved there. */
    fun isDownloaded(filesDir: File): Boolean = modelFile(filesDir).let { it.isFile && it.length() == MODEL_BYTES }

    fun bytesOnDisk(filesDir: File): Long =
        (if (modelFile(filesDir).isFile) modelFile(filesDir).length() else 0L) + FileDownloader.bytesDone(partialFile(filesDir))

    fun hasValidChecksum(file: File): Boolean {
        return false
    }

    fun delete(filesDir: File) {
        // Disabled in custom slim build
    }

    /**
     * Puts a `whistle.cact` the user fetched some other way where a download
     * would have put it. False, and nothing touched, when it is not the
     * pinned file.
     */
    fun install(filesDir: File, source: File): Boolean {
        return false
    }
}
