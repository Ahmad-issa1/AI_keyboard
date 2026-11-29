package com.wasimaster.wmkeyboard.core.upscale

import android.content.Context
import android.graphics.Bitmap
import com.wasimaster.wmkeyboard.core.imagegen.ImageGen
import com.wasimaster.wmkeyboard.core.imagegen.ImageGenDownloads
import com.wasimaster.wmkeyboard.core.imagegen.ImageGenEvent
import com.wasimaster.wmkeyboard.core.modules.FeatureModules
import com.wasimaster.wmkeyboard.core.modules.FeatureModules.awaitInstalled
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The one way the app enlarges a picture: fetches what is missing (the MNN
 * library where it is delivered on demand, then the kind's network), and runs
 * [UpscaleEngine] in the sticker generator's process through [ImageGen], so a
 * large picture's memory is never the keyboard's or the settings app's.
 *
 * Used by the sticker editor, the gallery's photo editor, and the keyboard's
 * send path for small stickers going to an app that wants a 512 square.
 */
object Upscaler {

    sealed interface Event {
        /** The runtime or the network is downloading: [bytes] of [total], total 0 while unknown. */
        data class Downloading(val bytes: Long, val total: Long) : Event

        /** [done] of [total] tiles drawn. */
        data class Working(val done: Int, val total: Int) : Event

        data class Done(val file: File) : Event

        data class Failed(val message: String) : Event
    }

    private val fetching = Mutex()

    /** Whether [kind] runs here without downloading anything first. */
    fun ready(context: Context, kind: UpscaleKind): Boolean =
        FeatureModules.imagegen.installed && UpscaleModels.isDownloaded(context.noBackupFilesDir, UpscaleModels.Model.of(kind))

    /** What a first run of [kind] downloads, in bytes, not counting the runtime library. */
    fun downloadBytes(context: Context, kind: UpscaleKind): Long {
        return 0L
    }

    /**
     * [kind]'s NPU build when it should be fetched now: there is one for this
     * phone's Snapdragon, Qualcomm's runtime is already here (the upscaler
     * never fetches that on its own), and the build is not on disk yet. The
     * CPU network is fetched as well, which is what runs if the NPU fails.
     */
    /**
     * Enlarges [input] by [factor] into [output]: [Event.Downloading] while
     * anything is fetched, [Event.Working] per tile, then one [Event.Done] or
     * [Event.Failed]. A collection cancelled before it ends stops the run.
     */
    fun upscale(context: Context, input: File, output: File, kind: UpscaleKind, factor: Int): Flow<Event> = flow {
        try {
            ensure(context.applicationContext, kind) { bytes, total -> emit(Event.Downloading(bytes, total)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ImageGenDownloads.FailedException) {
            emit(Event.Failed(context.getString(e.messageRes, e.messageArg)))
            return@flow
        } catch (e: IOException) {
            emit(Event.Failed(e.message ?: e.javaClass.simpleName))
            return@flow
        }
        var finished = false
        ImageGen.upscale(context, UpscaleRequest(input.path, output.path, kind, factor)).collect { event ->
            when (event) {
                is ImageGenEvent.Progress -> emit(Event.Working(event.step, event.steps))
                is ImageGenEvent.Image -> {
                    finished = true
                    emit(Event.Done(event.file))
                }
                is ImageGenEvent.Failed -> {
                    finished = true
                    emit(Event.Failed(event.message))
                }
                else -> Unit
            }
        }
        if (!finished) emit(Event.Failed("stopped"))
    }

    /**
     * [bitmap] enlarged by [factor], or null when it failed; [onEvent] sees
     * every event on the way. The bitmap goes through a PNG in the cache,
     * which is how pictures cross into the upscaler's process.
     */
    suspend fun upscale(
        context: Context,
        bitmap: Bitmap,
        kind: UpscaleKind,
        factor: Int,
        onEvent: (Event) -> Unit,
    ): Bitmap? {
        return null
    }

    /** Where pictures wait for the upscaler and come back from it. */
    fun workDir(context: Context): File = File(context.cacheDir, WORK_DIR).apply { mkdirs() }

    /** Fetches the runtime library and [kind]'s network when either is missing, and its NPU build where it would run. */
    private suspend fun ensure(context: Context, kind: UpscaleKind, onBytes: suspend (Long, Long) -> Unit) {
        // Disabled in custom slim build
    }

    private const val WORK_DIR = "upscale"
    private const val PNG_QUALITY = 100
}
