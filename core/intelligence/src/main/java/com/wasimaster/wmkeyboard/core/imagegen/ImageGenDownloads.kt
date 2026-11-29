package com.wasimaster.wmkeyboard.core.imagegen

import android.content.Context
import androidx.annotation.StringRes
import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.core.modules.FeatureModules
import com.wasimaster.wmkeyboard.core.modules.FeatureModules.awaitInstalled
import com.wasimaster.wmkeyboard.core.modules.ModuleFailure
import com.wasimaster.wmkeyboard.core.modules.ModuleState
import com.wasimaster.wmkeyboard.core.netlog.NetSource
import com.wasimaster.wmkeyboard.core.ocr.screenText
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The sticker generator's downloads: a catalog model's pinned files, the
 * picture filter beside the first one, and the runtime module first wherever
 * it is delivered on demand, so the screen shows one bar for all of it.
 *
 * Each file goes through [FileDownloader]: parallel ranges into a `.part`
 * that resumes piece by piece, and its name only after its SHA-256 matched.
 * An NPU build arrives as Qualcomm's zip, checked whole and then unpacked;
 * the zip is deleted once its files are out.
 */
object ImageGenDownloads {

    sealed interface Status {
        data object NotDownloaded : Status
        data class Downloading(val bytes: Long, val total: Long) : Status
        data object Downloaded : Status
        data class Failed(@StringRes val messageRes: Int, val messageArg: String = "") : Status
    }

    private const val SPACE_MARGIN_BYTES = 128L * 1024 * 1024
    private const val BUFFER_BYTES = 64 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = HashMap<String, Job>()
    private val _states = MutableStateFlow<Map<String, Status>>(emptyMap())

    /** By catalog model id. */
    val states: StateFlow<Map<String, Status>> = _states.asStateFlow()

    fun refresh(context: Context) {
        // Disabled in custom slim build
    }

    private fun ready(dir: File, model: ImageGenModels.Catalog) =
        ImageGenModels.isDownloaded(dir, model) && ImageGenModels.safetyDownloaded(dir)

    /** Whether [model] and its runtime are both here. Never downloads anything. */
    fun ready(context: Context, model: ImageGenModels.Catalog): Boolean =
        model.runsHere && FeatureModules.imagegen.installed && ready(context.noBackupFilesDir, model)

    /** Downloads [model] (and the picture filter, and the runtime module). Idempotent. */
    fun start(context: Context, model: ImageGenModels.Catalog) {
        // Disabled in custom slim build
    }

    fun cancel(model: ImageGenModels.Catalog) {
        // Disabled in custom slim build
    }

    /** Deletes [model]'s files; the picture filter goes with the last model. */
    fun delete(context: Context, model: ImageGenModels.Catalog) {
        // Disabled in custom slim build
    }

    /** Fetches only the picture filter, for an imported model. */
    suspend fun ensureSafety(context: Context) {
        // Disabled in custom slim build
    }

    /** The failure of [online]'s library, saying why when the connection is not the reason. */
    private fun libraryFailed(state: ModuleState, @StringRes online: Int): FailedException =
        ModuleFailure.message(state, online).let { FailedException(it.res, it.arg) }

    internal class FailedException(@StringRes val messageRes: Int, val messageArg: String = "") : IOException()

    /** What is still missing, each with where it goes. */
    private suspend fun download(dir: File, model: ImageGenModels.Catalog, parts: List<Pair<File, ImageGenModels.Part>>) {
        // Disabled in custom slim build
    }

    /**
     * [part] into [target], through a `.part` beside it that resumes and is
     * renamed only once its SHA-256 matches. Also the upscaler's way in
     * (com.wasimaster.wmkeyboard.core.upscale.Upscaler), logged as [source].
     */
    internal suspend fun fetchVerified(
        part: ImageGenModels.Part,
        target: File,
        source: NetSource = NetSource.DOWNLOAD_IMAGEGEN,
        onBytes: (Long) -> Unit,
    ) {
        // Disabled in custom slim build
    }

    /** Unpacks [names] from Qualcomm's zip (one folder inside it) into [into], then stamps it complete. */
    /** This phone's NPU chip, for the screen: null when the NPU model is not offered. */
    val npuChip: String? get() = ImageGenModels.Catalog.SD15_NPU.npuBuild()?.soc
}
