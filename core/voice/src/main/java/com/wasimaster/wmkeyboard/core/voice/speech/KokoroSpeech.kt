package com.wasimaster.wmkeyboard.core.voice.speech

import java.io.File
import java.util.Locale
import kotlinx.coroutines.runBlocking

/**
 * Text to samples with Kokoro ([KokoroVoices]) through sherpa-onnx's offline
 * TTS in libwmsherpa (`kokoro_jni.cpp`). The model stays open between
 * requests (opening its 114 MB takes about a second) until [release]; a
 * change of language reopens it with that language's lexicon first.
 *
 * Runs on [MmsSpeech.dispatcher], the speech-out thread, so a voice of either
 * kind is only ever used from one thread.
 */
object KokoroSpeech {

    private val threads: Int = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

    private var handle = 0L
    private var openLanguage: KokoroVoices.Language? = null

    /** Kokoro's rate: 24 kHz for every speaker. */
    var sampleRate: Int = 24_000
        private set

    /**
     * [text] (one piece from [MmsText.pieces]) in [locale] read by the speaker
     * picked for its language at [rate] (1 = the voice's pace), or null when
     * the model will not open or has nothing to say. On [MmsSpeech.dispatcher] only.
     */
    fun synthesize(filesDir: File, text: String, locale: Locale, rate: Float): FloatArray? {
        return null
    }

    /** The language the model is open for, or null; for the Resources screen. */
    fun loaded(): String? = openLanguage?.takeIf { handle != 0L }?.lang

    /** Closes the model. On [MmsSpeech.dispatcher] only. */
    fun release() {
        // Disabled in custom slim build
    }

    /** Closes the model before its files go. Any thread. */
    fun forget() {
        // Disabled in custom slim build
    }
}
