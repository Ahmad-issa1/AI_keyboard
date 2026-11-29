package com.wasimaster.wmkeyboard.core.vocab

import androidx.annotation.StringRes
import com.wasimaster.wmkeyboard.common.R as CommonR
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Downloads [VocabCatalog] packs and their translation sidecars into
 * [VocabPacks]. Modeled on `EmojiDictDownloadManager`: a process singleton
 * with its own IO scope, a StateFlow of per-pack status, and downloads that
 * queue behind one another. Nothing here runs by itself — every download is
 * a tap — so there is no give-up list and no automatic pass.
 *
 * Pipeline: HTTP stream → gzip inflate → the inflated JSON streamed to
 * `<id>.wmvocab.json.part` → [VocabPackFile.decode] of that file →
 * delete-then-rename. The pack lands inflated so every later reader is one
 * parse.
 */
object VocabDownloadManager {

    sealed interface DownloadStatus {
        data object NotDownloaded : DownloadStatus
        data object Queued : DownloadStatus
        data class Downloading(val bytes: Long, val totalBytes: Long) : DownloadStatus
        data class Downloaded(val wordCount: Int, val sizeBytes: Long) : DownloadStatus

        /** [messageRes] takes [messageArg] as its one format argument when that is not empty. */
        data class Failed(
            val reason: FailReason,
            @StringRes val messageRes: Int,
            val messageArg: String = "",
        ) : DownloadStatus
    }

    enum class FailReason { NETWORK, MALFORMED, OTHER }

    private const val USER_AGENT = "WMKeyboard vocabulary downloader"
    private const val PROGRESS_INTERVAL_MS = 200L
    /** What [VocabPackFile.decode] reads at most: a bigger pack would download and never load. */
    private const val MAX_INFLATED_BYTES = VocabPackFile.MAX_BYTES

    /** A translation sidecar's ceiling, as it was before downloads went to disk. */
    private const val MAX_TRANSLATION_BYTES = 16L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Mutex()
    private val jobs = HashMap<String, Job>()

    private val _states = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())

    /** Pack id → status, for every catalogue pack touched so far. */
    val states: StateFlow<Map<String, DownloadStatus>> = _states.asStateFlow()

    private val _translationStates = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())

    /** `"<packId>/<code>"` → status for translation sidecars. */
    val translationStates: StateFlow<Map<String, DownloadStatus>> = _translationStates.asStateFlow()

    private val _completions = MutableSharedFlow<String>(extraBufferCapacity = 32)

    /** Emits a pack id once its file (or a sidecar of it) landed on disk. */
    val completions: SharedFlow<String> = _completions.asSharedFlow()

    /** Seeds [states] from disk; call when a pack list appears. */
    suspend fun refresh(filesDir: File) = withContext(Dispatchers.IO) {
        _states.update { current ->
            VocabCatalog.entries.associate { entry ->
                val status = current[entry.id]
                val resting = status == null || status is DownloadStatus.Downloaded ||
                    status is DownloadStatus.NotDownloaded
                entry.id to if (!resting) {
                    status
                } else {
                    val file = VocabPacks.packFile(filesDir, entry.langId, entry.id)
                    val disabled = File(file.parentFile, file.name + VocabPacks.DISABLED_SUFFIX)
                    val present = listOf(file, disabled).firstOrNull { it.isFile }
                    if (present != null) DownloadStatus.Downloaded(entry.wordCount, present.length()) else DownloadStatus.NotDownloaded
                }
            }
        }
        _translationStates.update { current ->
            val out = HashMap<String, DownloadStatus>()
            for (entry in VocabCatalog.entries) {
                for (code in entry.translationCodes) {
                    val key = translationKey(entry.id, code)
                    val status = current[key]
                    val resting = status == null || status is DownloadStatus.Downloaded ||
                        status is DownloadStatus.NotDownloaded
                    out[key] = if (!resting) {
                        status
                    } else {
                        val file = VocabPacks.translationFile(filesDir, entry.langId, entry.id, code)
                        if (file.isFile) DownloadStatus.Downloaded(0, file.length()) else DownloadStatus.NotDownloaded
                    }
                }
            }
            out
        }
    }

    fun translationKey(packId: String, code: String): String = "$packId/$code"

    /**
     * Downloads (or re-downloads) one pack; the row shows progress meanwhile.
     * [translations] are the sidecar codes to fetch right after it lands, so
     * a pack arrives with the user's languages rather than waiting for a
     * second visit to the packs screen.
     */
    fun start(filesDir: File, entry: VocabCatalogEntry, translations: Collection<String> = emptyList()) {
        // Disabled in custom slim build
    }

    /** Downloads translation sidecars for [codes] the catalogue offers for [entry]. */
    fun startTranslations(filesDir: File, entry: VocabCatalogEntry, codes: Collection<String>) {
        // Disabled in custom slim build
    }

    fun cancel(id: String) {
        // Disabled in custom slim build
    }

    fun delete(filesDir: File, entry: VocabCatalogEntry) {
        // Disabled in custom slim build
    }

    fun deleteTranslation(filesDir: File, entry: VocabCatalogEntry, code: String) {
        // Disabled in custom slim build
    }

    /** Whether [file]'s first non-blank character opens a JSON object. */
    private fun startsWithBrace(file: File): Boolean = file.inputStream().buffered().use { input ->
        var b = input.read()
        while (b >= 0 && Character.isWhitespace(b)) b = input.read()
        b == '{'.code
    }

    private class FailedException(
        val reason: FailReason,
        @StringRes val messageRes: Int,
        val messageArg: String = "",
    ) : IOException()

    private class CountingInputStream(private val wrapped: InputStream) : InputStream() {
        @Volatile
        var bytesRead = 0L

        override fun read(): Int = wrapped.read().also { if (it >= 0) bytesRead++ }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            wrapped.read(b, off, len).also { if (it > 0) bytesRead += it }

        override fun close() = wrapped.close()
    }

    /**
     * Streams a gzipped text file inflated into [target], reporting compressed
     * progress. Straight to disk: held as a String on the way, a large pack
     * cost several times its size in heap (UTF-16, plus every doubling of the
     * builder and the copy out of it) and ran small heaps out of memory.
     */
}
