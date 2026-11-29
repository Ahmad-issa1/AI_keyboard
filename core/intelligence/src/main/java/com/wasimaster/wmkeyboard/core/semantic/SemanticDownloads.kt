package com.wasimaster.wmkeyboard.core.semantic

import android.content.Context
import androidx.annotation.StringRes
import com.wasimaster.wmkeyboard.common.R as CommonR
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The downloads of [SemanticModels]' two packs, the LiteRT interpreter
 * first wherever it is delivered on demand (Play's `:feature:litert`, or the
 * pinned library on a GitHub or F-Droid build), so the settings row shows one
 * bar for both, as the sticker editor's background remover does.
 *
 * Each file goes through [FileDownloader]: parallel ranges into a `.part`
 * that resumes piece by piece, and its name only after its SHA-256 matched.
 * Process-wide, like [com.wasimaster.wmkeyboard.core.ocr.OcrPacks]: the
 * settings row and the keyboard collect the same [states].
 */
object SemanticDownloads {

    sealed interface Status {
        data object NotDownloaded : Status

        /** [total] is every byte this pack still had to fetch when it started, the module's included. */
        data class Downloading(val bytes: Long, val total: Long) : Status
        data object Downloaded : Status

        /** [messageRes] is the text to show; [messageArg] its one argument, or "". */
        data class Failed(@StringRes val messageRes: Int, val messageArg: String = "") : Status
    }

    private const val SPACE_MARGIN_BYTES = 64L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = HashMap<SemanticModels.Pack, Job>()

    private val _states = MutableStateFlow<Map<SemanticModels.Pack, Status>>(emptyMap())

    val states: StateFlow<Map<SemanticModels.Pack, Status>> = _states.asStateFlow()

    /** Seeds [states] from disk; call when a screen that shows them appears. */
    fun refresh(context: Context) {
        // Disabled in custom slim build
    }

    /** Whether [pack] and what runs it are both here. Never downloads anything. */
    fun ready(context: Context, pack: SemanticModels.Pack): Boolean =
        SemanticModels.SUPPORTED && FeatureModules.litert.installed && SemanticModels.isDownloaded(context.noBackupFilesDir, pack) &&
            (pack == SemanticModels.Pack.TEXT || SemanticModels.isDownloaded(context.noBackupFilesDir, SemanticModels.Pack.TEXT))

    /**
     * Downloads [pack], and the text pack first when [pack] is the pictures
     * one, since a picture is only ever found by a typed query. Idempotent.
     */
    fun start(context: Context, pack: SemanticModels.Pack) {
        // Disabled in custom slim build
    }

    fun cancel(pack: SemanticModels.Pack) {
        // Disabled in custom slim build
    }

    /**
     * Deletes [pack]'s files; the text pack takes the pictures with it, which
     * cannot work alone, and the NPU encoder ([SemanticNpu]), which needs its
     * token table.
     */
    fun delete(context: Context, pack: SemanticModels.Pack) {
        // Disabled in custom slim build
    }

    /**
     * Installs one model file the user fetched by hand: its release asset or
     * its plain name, checked against the same digest a download is.
     * Returns the part it was, or null for any other file, which is left out.
     */
    fun install(context: Context, name: String, source: File): SemanticModels.Part? {
        return null
    }

    /** The failure of [online]'s library, saying why when the connection is not the reason. */
    private fun libraryFailed(state: ModuleState, @StringRes online: Int): FailedException =
        ModuleFailure.message(state, online).let { FailedException(it.res, it.arg) }

    private class FailedException(@StringRes val messageRes: Int, val messageArg: String = "") : IOException()

    private suspend fun download(dir: File, pack: SemanticModels.Pack, parts: List<SemanticModels.Part>) {
        // Disabled in custom slim build
    }
}
