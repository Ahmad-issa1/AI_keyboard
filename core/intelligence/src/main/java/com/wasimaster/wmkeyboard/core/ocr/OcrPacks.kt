package com.wasimaster.wmkeyboard.core.ocr

import androidx.annotation.StringRes
import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.core.modules.FeatureModules
import com.wasimaster.wmkeyboard.core.modules.FeatureModules.awaitInstalled
import com.wasimaster.wmkeyboard.core.modules.ModuleFailure
import com.wasimaster.wmkeyboard.core.modules.ModuleState
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Tesseract language data on disk, and its downloads; and PaddleOCR's
 * models, one pack named [PaddleOcrModel.PACK] made of three files in a
 * directory of their own, the graphs in this build's runtime's format (see
 * [PaddleOcrModel]).
 *
 * Packs live in `filesDir/ocr/tessdata/<pack>.traineddata`, which is the
 * directory handed to Tesseract as its data path. A download goes through
 * [FileDownloader] into a `.part` and is renamed into place only when
 * complete, so a pack that exists is whole; an interrupted one continues
 * where it stopped, and Delete clears what it left.
 *
 * Process-wide like the Whisper downloader: the keyboard panel and the
 * settings page both collect [states], and a download started in one shows in
 * the other.
 */
object OcrPacks {

    sealed interface Status {
        data object NotDownloaded : Status

        /** [total] is the expected size, from the server or the pack table. */
        data class Downloading(val bytes: Long, val total: Long) : Status
        data object Downloaded : Status

        /**
         * [messageRes] is the text to show. [messageArg] is its one format
         * argument, or "" when it takes none.
         */
        data class Failed(@StringRes val messageRes: Int, val messageArg: String = "") : Status
    }

    private const val SPACE_MARGIN_BYTES = 16L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = mutableMapOf<String, Job>()

    private val _states = MutableStateFlow<Map<String, Status>>(emptyMap())

    /** Pack name -> status, for every pack looked at so far. */
    val states: StateFlow<Map<String, Status>> = _states.asStateFlow()

    /** The directory Tesseract reads packs from. */
    fun dataDir(filesDir: File): File = File(filesDir, "ocr/tessdata")

    fun file(filesDir: File, pack: String): File = File(dataDir(filesDir), "$pack.traineddata")

    fun isDownloaded(filesDir: File, pack: String): Boolean =
        if (pack == PaddleOcrModel.PACK) PaddleOcrModel.isDownloaded(filesDir) else file(filesDir, pack).isFile

    /** Every pack on disk, whether or not an enabled language still uses it. */
    fun downloaded(filesDir: File): List<String> =
        dataDir(filesDir).listFiles { f -> f.isFile && f.name.endsWith(".traineddata") }
            ?.map { it.name.removeSuffix(".traineddata") }
            ?.sorted()
            .orEmpty() + listOfNotNull(PaddleOcrModel.PACK.takeIf { PaddleOcrModel.isDownloaded(filesDir) })

    /**
     * The gate whose library reads [pack]: Tesseract's own, or Paddle's
     * runtime ([PaddleOcr.module]: LiteRT, or MNN in the sticker generator's
     * library). A Play module or a native download; installed wherever the
     * library is in the APK.
     */
    fun moduleFor(pack: String) =
        if (pack == PaddleOcrModel.PACK) PaddleOcr.module else FeatureModules.ocr

    /** Seeds [states] from disk for [packs]; call when a list of packs appears. */
    fun refresh(filesDir: File, packs: Collection<String>) {
        // Disabled in custom slim build
    }

    fun start(filesDir: File, pack: String) {
        // Disabled in custom slim build
    }

    /** The pack a `<pack>.traineddata` file named [name] is, or null for any other file. */
    fun packOf(name: String): String? =
        name.removeSuffix(".traineddata").takeIf { name.endsWith(".traineddata") && it in OcrLanguages.allPacks }

    /**
     * Installs [pack] from a copy the user fetched some other way (the same
     * `tessdata_fast` file the download fetches). Nothing can check it before
     * Tesseract opens it; a file Tesseract will not load is caught there and
     * [markBroken], as a bad download would be. Runs on the caller's thread.
     */
    fun install(filesDir: File, pack: String, source: File) {
        // Disabled in custom slim build
    }

    /**
     * Installs one of Paddle's three files from a copy the user fetched by
     * hand. False when it is not the published file, which is then left out.
     * The pack counts as downloaded once all three are in. Runs on the
     * caller's thread.
     */
    fun installPaddle(filesDir: File, part: PaddleOcrModel.Part, source: File): Boolean {
        return false
    }

    fun cancel(pack: String) {
        // Disabled in custom slim build
    }

    fun delete(filesDir: File, pack: String) {
        // Disabled in custom slim build
    }

    /**
     * For a pack that is on disk but that Tesseract would not load: deletes
     * it and reports it failed, so the scanner and the settings page offer
     * the download again instead of reading nothing with it.
     */
    fun markBroken(filesDir: File, pack: String) {
        // Disabled in custom slim build
    }

    private fun partFile(filesDir: File, pack: String): File =
        File(dataDir(filesDir), "$pack.traineddata.part")

    private fun paddlePartFile(filesDir: File, part: PaddleOcrModel.Part): File =
        File(PaddleOcrModel.dir(filesDir), "${part.fileName}.part")

    /** A failure that already knows its message; see [Status.Failed]. */
    /** The failure of [online]'s library, saying why when the connection is not the reason. */
    private fun libraryFailed(state: ModuleState, @StringRes online: Int): FailedException =
        ModuleFailure.message(state, online).let { FailedException(it.res, it.arg) }

    private class FailedException(@StringRes val messageRes: Int, val messageArg: String = "") :
        IOException()

    private fun checkSpace(dir: File, expected: Long) {
        // Disabled in custom slim build
    }

    private suspend fun download(filesDir: File, pack: String) {
        // Disabled in custom slim build
    }

    /**
     * Paddle's three files, one after another, each checked against its
     * digest before it is moved into place. A file already there from an
     * earlier, interrupted run is kept.
     */
    /** Fetches [url] into [target], [size] bytes long or as long as the server says. */
}
