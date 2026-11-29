package com.wasimaster.wmkeyboard.core.voice.whisper

import androidx.annotation.StringRes
import com.wasimaster.wmkeyboard.common.R as CommonR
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
 * Downloads Whisper models from Hugging Face into [WhisperStore]'s layout.
 *
 * Process-level singleton with its own IO scope so progress survives
 * recomposition, navigation, and process death; the settings UI just collects
 * [states]. No WorkManager/foreground service (the app uses neither): leaving
 * the app can stop a download, but [FileDownloader]'s `.part` and its resume
 * map continue every piece exactly where it stopped.
 *
 * A LiteRT model is **two files** (the `.tflite` and its `filters_vocab_*.bin`),
 * downloaded sequentially into one directory; both must land before the model
 * counts as downloaded. The combined progress bar spans both. A whisper.cpp
 * model is one `.bin`, fetched from a pinned commit and checked against its
 * SHA-256 before it counts. Every repo is public, so there is no token or
 * license/gating path — only network, space and damaged-file failures.
 */
object WhisperDownloadManager {

    sealed interface DownloadStatus {
        data object NotDownloaded : DownloadStatus

        /** [total] is -1 while unknown (no Content-Length yet). */
        data class Downloading(val bytes: Long, val total: Long) : DownloadStatus

        /** Cancelled or interrupted with a `.part` on disk — resumable. */
        data class Paused(val bytes: Long, val total: Long) : DownloadStatus
        data object Downloaded : DownloadStatus

        /**
         * [messageRes] is the text to show the user. [messageArg] is the one
         * format argument that text takes, or "" when it takes none. The UI
         * resolves the pair together:
         * `if (messageArg.isEmpty()) stringResource(messageRes)`
         * `else stringResource(messageRes, messageArg)`.
         */
        data class Failed(
            val reason: FailReason,
            @StringRes val messageRes: Int,
            val messageArg: String = "",
        ) : DownloadStatus
    }

    enum class FailReason { NETWORK, NO_SPACE, OTHER }

    /** Free space to leave untouched after a download completes. */
    private const val SPACE_MARGIN_BYTES = 64L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var activeId: String? = null

    private val _states = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())

    /** Model id → status for every catalog entry touched so far. */
    val states: StateFlow<Map<String, DownloadStatus>> = _states.asStateFlow()

    val isBusy: Boolean get() = activeJob?.isActive == true

    /** Seeds [states] from disk; call when the model manager UI appears. */
    fun refresh(filesDir: File) {
        // Disabled in custom slim build
    }

    fun start(filesDir: File, model: WhisperModel) {
        // Disabled in custom slim build
    }

    /** What [install] made of a file. */
    sealed interface Installed {
        /** [model] now has both files. */
        data class Ready(val model: WhisperModel) : Installed

        /** [model]'s graph is in place and still needs [vocabFile] beside it. */
        data class NeedsVocab(val model: WhisperModel, val vocabFile: String) : Installed

        /** A vocab file, kept for [models]; those already on disk now have it. */
        data class Vocab(val models: List<WhisperModel>) : Installed
    }

    /**
     * Whether [name], [size] bytes long, is one of the catalog's files. A graph
     * is matched on its name *and* its exact size, because two repos publish a
     * `whisper-tiny.en.tflite` and only one of them works (#207).
     */
    fun recognises(name: String, size: Long): Boolean =
        candidates(name, size).isNotEmpty() ||
            WhisperCatalog.models.any { !it.ggml && it.vocabFile == name && it.vocabBytes == size }

    private fun candidates(name: String, size: Long): List<WhisperModel> =
        WhisperCatalog.models.filter { it.modelFile == name && it.modelBytes == size }

    /**
     * The catalog model [file] is. Several fine-tunes share a name and a size
     * (two `ggml-model-q5_0.bin` turbos, #1224), so between those the hash
     * decides; a lone match is checked against its hash in [install].
     */
    /**
     * Puts a file the user fetched some other way where a download would have
     * put it. A vocab goes to every model on the device that is waiting for it
     * and into [WhisperStore.vocabPool] for the ones that are not; a graph
     * takes its vocab from there when it can. Returns null for a file that is
     * not in the catalog. Runs on the caller's thread.
     */
    fun install(filesDir: File, file: File, name: String): Installed? {
        return null
    }

    /**
     * A whisper.cpp model that is in no catalog (#1224): a fine-tune the user
     * found elsewhere, told by its [header]. Kept as their own model, which
     * dictation routes like any other. Runs on the caller's thread.
     */
    fun installCustom(filesDir: File, file: File, name: String, header: WhisperCustomModels.Header): WhisperModel {
        check(!isBusy) { "a download is running" }
        val model = WhisperCustomModels.install(filesDir, file, name, header)
        refresh(filesDir)
        return model
    }

    /** [source] copied to [target] through a `.part`, so [target] is only ever whole. */
    fun cancel() {
        activeJob?.cancel()
    }

    fun delete(filesDir: File, model: WhisperModel) {
        // Disabled in custom slim build
    }

    /**
     * A download failure that already knows which message the UI should show.
     * The exception's own `message` stays null: the text lives in [messageRes]
     * so it follows the app language.
     */
    private class FailedException(
        val reason: FailReason,
        @StringRes val messageRes: Int,
        val messageArg: String = "",
    ) : IOException()

    /**
     * One downloadable file within a model — the exact final file, its `.part`,
     * remote name, and approximate size (progress fallback + space preflight).
     */
    private data class Part(val url: String, val finalFile: File, val approxBytes: Long) {
        val partFile: File get() = File(finalFile.parentFile, "${finalFile.name}.part")
    }

}
