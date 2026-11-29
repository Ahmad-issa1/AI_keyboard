package com.wasimaster.wmkeyboard.core.voice.speech

import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.core.voice.executorch.EtDownloadManager.Status
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Downloads Kokoro ([KokoroVoices]): sherpa-onnx's `.tar.bz2`, resumable and
 * checked against its pinned SHA-256 ([PinnedDownload]), then unpacked into
 * `filesDir/kokoro/<package>/`, keeping only [KokoroVoices.KEEP], and the
 * archive deleted. The model is Apache-2.0, so nothing asks first.
 */
object KokoroDownloads {

    /** The archive and what is unpacked from it (about 160 MB) at once, with room to spare. */
    private const val SPACE_NEEDED = KokoroVoices.ARCHIVE_BYTES + 170L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _status = MutableStateFlow<Status>(Status.NotDownloaded)

    val status: StateFlow<Status> = _status.asStateFlow()

    val isBusy: Boolean get() = job?.isActive == true

    private fun archive(filesDir: File) = File(KokoroVoices.rootDir(filesDir), "${KokoroVoices.PACKAGE}.tar.bz2")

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

    /**
     * Writes the archive's [KokoroVoices.KEEP] files flat into [into]: ustar
     * headers, regular files only, names taken after their last slash, so no
     * entry can write outside [into].
     */
}
