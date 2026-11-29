package com.wasimaster.wmkeyboard.core.tools.offlinedict

import java.io.File
import java.io.InputStream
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Downloads [OfflineDictionaryCatalog] packs into [OfflineDictionaries], the
 * way `VocabDownloadManager` fetches vocabulary packs: a process singleton,
 * one download at a time, a StateFlow per pack. Every download is a tap.
 * The file streams straight through gzip to disk; nothing holds it in memory.
 */
object OfflineDictionaryDownloads {

    sealed interface Status {
        data object NotDownloaded : Status
        data object Queued : Status
        data class Downloading(val bytes: Long, val totalBytes: Long) : Status
        /** [outdated]: an older build of the pack, which a download replaces (#1085). */
        data class Downloaded(val sizeBytes: Long, val outdated: Boolean = false) : Status

        /** [httpStatus] is the server's answer when it refused, 0 for a network or file failure. */
        data class Failed(val notAPack: Boolean, val httpStatus: Int = 0) : Status
    }

    private const val USER_AGENT = "WMKeyboard dictionary downloader"
    private const val PROGRESS_INTERVAL_MS = 200L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Mutex()
    private val jobs = HashMap<String, Job>()

    private val _states = MutableStateFlow<Map<String, Status>>(emptyMap())

    /** Pack id → status. */
    val states: StateFlow<Map<String, Status>> = _states.asStateFlow()

    /** Seeds [states] from disk, leaving a download in flight alone. */
    fun refresh(filesDir: File) {
        // Disabled in custom slim build
    }

    fun start(filesDir: File, pack: OfflineDictionaryPack) {
        // Disabled in custom slim build
    }

    fun cancel(id: String) {
        // Disabled in custom slim build
    }

    fun delete(filesDir: File, id: String) {
        // Disabled in custom slim build
    }

    private class CountingInputStream(private val wrapped: InputStream) : InputStream() {
        @Volatile
        var bytesRead = 0L

        override fun read(): Int = wrapped.read().also { if (it >= 0) bytesRead++ }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            wrapped.read(b, off, len).also { if (it > 0) bytesRead += it }

        override fun close() = wrapped.close()
    }
}
