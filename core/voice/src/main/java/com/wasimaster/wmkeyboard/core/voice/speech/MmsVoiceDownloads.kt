package com.wasimaster.wmkeyboard.core.voice.speech

import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.core.voice.executorch.EtDownloadManager.Status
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
 * Downloads MMS voices into `filesDir/mms-tts/<code>/`, one at a time, with
 * the dictation models' resume and hash check ([PinnedDownload]). Nothing
 * starts until the user has agreed to the weights' licence
 * ([NativeConsent.MMS]); the settings screen asks first.
 */
object MmsVoiceDownloads {

    private const val SPACE_MARGIN_BYTES = 32L * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var activeCode: String? = null
    private val _states = MutableStateFlow<Map<String, Status>>(emptyMap())

    /** Voice code → status, for the voices [refresh] was asked about and any started since. */
    val states: StateFlow<Map<String, Status>> = _states.asStateFlow()

    val isBusy: Boolean get() = job?.isActive == true

    /** Seeds [states] for [voices] from disk; call when the screen appears. */
    fun refresh(filesDir: File, voices: Collection<MmsVoice>) {
        // Disabled in custom slim build
    }

    fun start(filesDir: File, voice: MmsVoice) {
        // Disabled in custom slim build
    }

    fun cancel() {
        job?.cancel()
    }

    fun delete(filesDir: File, voice: MmsVoice) {
        // Disabled in custom slim build
    }

}
