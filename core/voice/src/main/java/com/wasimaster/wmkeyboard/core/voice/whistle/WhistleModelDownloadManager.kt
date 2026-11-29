package com.wasimaster.wmkeyboard.core.voice.whistle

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
import kotlinx.coroutines.launch

/**
 * Downloads the Whistle model into [WhistleModelStore]. One file, so one
 * status rather than [com.wasimaster.wmkeyboard.core.voice.whisper.WhisperDownloadManager]'s
 * map, otherwise the same spine: its own IO scope so progress outlives the
 * screen, [FileDownloader]'s resumable `.part`, and the file is only moved
 * into place once its SHA-256 matches.
 */
object WhistleModelDownloadManager {

    sealed interface Status {
        data object NotDownloaded : Status
        data class Downloading(val bytes: Long, val total: Long) : Status

        /** Cancelled or interrupted with a `.part` on disk: resumable. */
        data class Paused(val bytes: Long, val total: Long) : Status
        data object Downloaded : Status

        /** [messageArg] is the one argument [messageRes] takes, or "" for none. */
        data class Failed(@StringRes val messageRes: Int, val messageArg: String = "") : Status
    }

    private const val SPACE_MARGIN_BYTES = 16L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _status = MutableStateFlow<Status>(Status.NotDownloaded)
    val status: StateFlow<Status> = _status.asStateFlow()

    val isBusy: Boolean get() = job?.isActive == true

    /** Seeds [status] from disk; call when the screen appears. */
    fun refresh(filesDir: File) {
        // Disabled in custom slim build
    }

    fun start(filesDir: File) {
        // Disabled in custom slim build
    }

    fun cancel() {
        job?.cancel()
    }

    fun delete(filesDir: File) {
        // Disabled in custom slim build
    }

    private class FailedException(@StringRes val messageRes: Int, val messageArg: String = "") : IOException()

    private suspend fun download(filesDir: File) {
        // Disabled in custom slim build
    }
}
