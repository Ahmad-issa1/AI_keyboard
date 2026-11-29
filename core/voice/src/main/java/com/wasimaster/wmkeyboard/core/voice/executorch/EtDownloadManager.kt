package com.wasimaster.wmkeyboard.core.voice.executorch

import androidx.annotation.StringRes
import com.wasimaster.wmkeyboard.common.R as CommonR
import java.io.File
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
 * Downloads the ExecuTorch engines' models ([EtCatalog]) into [EtStore]: the
 * same spine as the Whistle and Whisper managers. Its own IO scope so progress
 * outlives the screen, a `.part` plus a Range request to resume, one model at
 * a time, and each file moved into place only once its SHA-256 matches.
 */
object EtDownloadManager {

    sealed interface Status {
        data object NotDownloaded : Status
        data class Downloading(val bytes: Long, val total: Long) : Status

        /** Cancelled or interrupted with a `.part` on disk: resumable. */
        data class Paused(val bytes: Long, val total: Long) : Status
        data object Downloaded : Status

        /** [messageArg] is the one argument [messageRes] takes, or "" for none. */
        data class Failed(@StringRes val messageRes: Int, val messageArg: String = "") : Status
    }

    private const val SPACE_MARGIN_BYTES = 32L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var activeId: String? = null
    private val _states = MutableStateFlow<Map<String, Status>>(emptyMap())

    /** Model id → status, for every model in [EtCatalog]. */
    val states: StateFlow<Map<String, Status>> = _states.asStateFlow()

    val isBusy: Boolean get() = job?.isActive == true

    /** Seeds [states] from disk; call when the screen appears. */
    fun refresh(filesDir: File) {
        // Disabled in custom slim build
    }

    fun start(filesDir: File, model: EtModel) {
        // Disabled in custom slim build
    }

    fun cancel() {
        job?.cancel()
    }

    fun delete(filesDir: File, model: EtModel) {
        // Disabled in custom slim build
    }


    private suspend fun download(filesDir: File, model: EtModel) {
        // Disabled in custom slim build
    }

}
