package com.wasimaster.wmkeyboard.core.voice.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Speech out: reads text aloud offline, with Kokoro where it is downloaded and
 * reads the language (English, Mandarin), else with the language's downloaded
 * MMS voice. The speaker buttons and Read back ask it first and fall back to
 * the phone's own synthesiser when it has neither ([speak] returns false).
 *
 * Sentences are synthesised one after another and played as each is ready, so
 * the first is heard while the rest are still being made. One instance per
 * owner; [release] when the owner goes.
 */
class SpeechOut(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var track: AudioTrack? = null

    /** The downloaded voice that reads [locale], or null when there is none or nothing to run it. */
    fun voiceFor(locale: Locale): MmsVoice? {
        return null
    }

    /** Whether Kokoro reads [locale] here: downloaded, a language it has, and the runtime in this build. */
    fun kokoroReads(locale: Locale): Boolean =
        MmsSpeech.runtimeShipped && KokoroVoices.languageFor(locale) != null &&
            KokoroVoices.isDownloaded(appContext.filesDir)

    /**
     * Reads [text] in [locale] at [rate] (1 = the voice's pace), stopping
     * whatever this instance was reading. False, with nothing started, when
     * no downloaded voice reads [locale]. [onDone] fires once, on a
     * background thread, when the reading ends, fails or is stopped.
     */
    fun speak(text: String, locale: Locale, rate: Float, onDone: (() -> Unit)? = null): Boolean {
        return false
    }

    private suspend fun play(pieces: List<String>, make: (String) -> FloatArray?, sampleRate: () -> Int) = coroutineScope {
        // The next sentence is made while this one plays: on a phone a
        // sentence takes about as long to make as to say, and made one after
        // the other each would wait out the whole of the one before.
        val ready = Channel<FloatArray>(capacity = 1)
        launch(MmsSpeech.dispatcher) {
            try {
                for (piece in pieces) {
                    make(piece)?.let { ready.send(it) }
                }
            } finally {
                ready.close()
            }
        }
        var written = 0L
        var out: AudioTrack? = null
        for (samples in ready) {
            val sink = out ?: openTrack(sampleRate())?.also { out = it }
            if (sink == null) {
                // No player: stop the maker too, or it waits on the channel forever.
                ready.cancel()
                break
            }
            // A short breath between sentences; VITS ends each one abruptly.
            if (written > 0) written += write(sink, FloatArray(sampleRate() * GAP_MS / 1000))
            written += write(sink, samples)
        }
        val sink = out ?: return@coroutineScope
        // Wait for the last samples to leave the speaker before saying done.
        while (isActive && (sink.playbackHeadPosition.toLong() and 0xFFFFFFFFL) < written) {
            delay(POLL_MS)
        }
    }

    private fun write(sink: AudioTrack, samples: FloatArray): Long {
        return 0L
    }

    private fun openTrack(sampleRate: Int): AudioTrack? = runCatching {
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val minBuffer = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBuffer, sampleRate * 4 / 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .also {
                it.play()
                track = it
            }
    }.getOrNull()

    private fun closeTrack() {
        // Disabled in custom slim build
    }

    /** Stops the reading in progress, if any; its [speak] callback still fires. */
    fun stop() {
        // Disabled in custom slim build
    }

    /**
     * Stops and frees this instance's player. The open voice stays for the
     * next owner, until [VOICE_IDLE_MS] after the last reading of any owner.
     */
    fun release() {
        stop()
        closeTrack()
    }

    private companion object {
        const val GAP_MS = 180
        const val POLL_MS = 40L

        /**
         * How long the open voice outlives the last reading. An MMS voice is
         * a 114 MB ONNX model and Kokoro's is 114 MB as well, and "the open
         * voice stays for the next owner" used to mean for the life of the
         * process: one word read aloud in the vocabulary or dictionary panel,
         * or one spoken AI answer, kept it resident until Android killed the
         * keyboard. The keyboard's idle release freed Kokoro only, and nothing
         * freed a voice the settings app's screens opened. Two minutes, the
         * keyboard's own idle wait: a reading soon after the last opens
         * nothing, a later one opens the voice again in about a second.
         */
        const val VOICE_IDLE_MS = 120_000L

        /** Readings under way across every instance; the voice is let go only at none. */
        private val reading = AtomicInteger(0)

        private val idleScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        @Volatile
        private var idleRelease: Job? = null

        fun readingStarted() {
        // Disabled in custom slim build
    }

        fun readingEnded() {
        // Disabled in custom slim build
    }
    }
}
