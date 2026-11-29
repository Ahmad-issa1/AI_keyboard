package com.wasimaster.wmkeyboard.core.xlit

import android.content.Context
import androidx.annotation.StringRes
import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.core.modules.DownloadedModuleGate
import com.wasimaster.wmkeyboard.core.modules.FeatureModules
import com.wasimaster.wmkeyboard.core.modules.FeatureModules.awaitInstalled
import com.wasimaster.wmkeyboard.core.modules.ModuleFailure
import com.wasimaster.wmkeyboard.core.modules.ModuleState
import com.wasimaster.wmkeyboard.core.ocr.screenText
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

/** The download of [IndicXlitModels.NATIVE], neural suggestions on the phonetic layouts. */
object IndicXlitDownloads : XlitDownloads(IndicXlitModels.NATIVE)

/** The download of [IndicXlitModels.LATIN], romanized dictation's model. */
object IndicXlitLatinDownloads : XlitDownloads(IndicXlitModels.LATIN)

/**
 * The download of one of [IndicXlitModels]' packs, ONNX Runtime first
 * wherever it is delivered on demand (Play's `:feature:onnx`, or the pinned
 * library on a GitHub or F-Droid build), so the settings row shows one bar
 * for both.
 *
 * Each file goes through [FileDownloader]: parallel ranges into a `.part`
 * that resumes piece by piece, and its name only after its SHA-256 matched.
 * Process-wide: the language screens and the keyboard read the same [status].
 */
sealed class XlitDownloads(private val pack: IndicXlitModels.Pack) {

    sealed interface Status {
        data object NotDownloaded : Status

        /** [total] is every byte still to fetch when it started, the runtime's included. */
        data class Downloading(val bytes: Long, val total: Long) : Status
        data object Downloaded : Status

        /** [messageRes] is the text to show; [messageArg] its one argument, or "". */
        data class Failed(@StringRes val messageRes: Int, val messageArg: String = "") : Status
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _status = MutableStateFlow<Status>(Status.NotDownloaded)

    val status: StateFlow<Status> = _status.asStateFlow()

    /** Seeds [status] from disk; call when a screen that shows it appears. */
    fun refresh(context: Context) {
        // Disabled in custom slim build
    }

    /**
     * Every byte a download would fetch now: the model files still missing,
     * plus ONNX Runtime and its bridge when they are delivered on demand and
     * not here yet. On a first download the runtime is most of it, so this is
     * what the settings row and the mobile-data question quote, not the
     * model's own size. A Play split reports no size before it starts and
     * counts as nothing here.
     */
    fun bytesToFetch(context: Context): Long =
        missingModelBytes(context.applicationContext.noBackupFilesDir) + runtimeBytesToFetch()

    private fun missingModelBytes(dir: File): Long = pack.parts
        .filter { pack.file(dir, it).let { f -> !f.isFile || f.length() != it.bytes } }
        .sumOf { it.bytes }

    private fun runtimeBytesToFetch(): Long =
        if (FeatureModules.onnx.installed) 0L else (FeatureModules.onnx as? DownloadedModuleGate)?.missingBytes ?: 0L

    /** Whether the model and what runs it are both here. Never downloads anything. */
    fun ready(context: Context): Boolean =
        FeatureModules.onnx.installed && pack.isDownloaded(context.noBackupFilesDir)

    /** Downloads the pack and the runtime. Idempotent. */
    fun start(context: Context) {
        // Disabled in custom slim build
    }

    /**
     * Puts [source], fetched some other way (#998), where its download would
     * put it, after the same size and digest check. False when it is not
     * [part]'s bytes. Blocking.
     */
    fun install(context: Context, part: IndicXlitModels.Part, source: File): Boolean {
        return false
    }

    /** Deletes the pack, for the storage screen; the keyboard drops what it read with it. */
    fun delete(context: Context) {
        // Disabled in custom slim build
    }

    /** The failure of [online]'s library, saying why when the connection is not the reason. */
    private fun libraryFailed(state: ModuleState, @StringRes online: Int): FailedException =
        ModuleFailure.message(state, online).let { FailedException(it.res, it.arg) }

    private class FailedException(@StringRes val messageRes: Int, val messageArg: String = "") : IOException()

    private companion object {
        const val SPACE_MARGIN_BYTES = 32L * 1024 * 1024
    }

    /** Fetches [parts], reporting them after the [alreadyFetched] bytes of the runtime. */
    private suspend fun download(dir: File, parts: List<IndicXlitModels.Part>, alreadyFetched: Long) {
        // Disabled in custom slim build
    }
}
