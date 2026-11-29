package com.wasimaster.wmkeyboard.core.input.rime

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.locks.ReentrantLock

/**
 * librime's one instance in this process: whether it can run, compiling
 * ("deploying") the installed schemas, and the single session every
 * [RimeComposer] types through.
 *
 * The keyboard asks from the main thread on every keystroke and must never
 * wait, so every session call takes [lock] with `tryLock`: while a deploy
 * holds it, or the library is not loaded, a composer gets null back and
 * converts with its built-in twin instead. Deploying and starting run on
 * [scope], off the main thread.
 *
 * The session mirrors the keyboard's buffer rather than the keys pressed:
 * the keyboard's contract hands a composer the whole reading each time
 * ([com.wasimaster.wmkeyboard.core.input.composer.Composer.candidates]), so
 * the session is given that reading, and kept, while the keyboard works
 * through it pick by pick. A pick that consumes a prefix leaves RIME's own
 * composition one segment further on, which is how its user dictionary
 * learns the whole phrase when the last piece is picked.
 */
object RimeRuntime {

    sealed interface Status {
        /** Nothing installed, or not asked yet. */
        data object Off : Status

        /** Before the first unlock: RIME's files are behind the credential. */
        data object Locked : Status

        /** The library is not on the device yet ([FeatureModules.rime]). */
        data object NeedsLibrary : Status

        /** Packs changed since the last deploy, or there never was one. */
        data object NeedsDeploy : Status

        /** Compiling [current], the [done]th of [total]. */
        data class Deploying(val done: Int, val total: Int, val current: String?) : Status

        data class Ready(val schemas: List<RimeSchema>) : Status

        /** The last deploy or start failed; [detail] is the system's English. */
        data class Failed(val detail: String) : Status
    }

    data class RimeSchema(val id: String, val name: String)

    /**
     * A menu, with how much of the asked-for input each candidate covers, in
     * input characters, and each candidate's comment: the spelling it was
     * found under where the schema hints spellings (`xi an`), else empty.
     */
    internal class Menu(val texts: List<String>, val consumed: IntArray, val comments: List<String>)

    private const val TAG = "RimeRuntime"

    private val mutableStatus = MutableStateFlow<Status>(Status.Off)
    val status: StateFlow<Status> = mutableStatus.asStateFlow()

    private val lock = ReentrantLock()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var filesDir: File? = null
    @Volatile private var version: String = ""
    @Volatile private var started = false
    @Volatile private var refreshJob: Job? = null
    @Volatile private var deployJob: Job? = null

    /** The compiled schemas' ids, in deploy order. */
    @Volatile
    var schemaIds: List<String> = emptyList()
        private set

    /** Bumped when what the session would answer changes: a deploy, a learnt pick. */
    @Volatile
    var generation: Int = 0
        private set

    // The session and its mirror of the keyboard's buffer; guarded by [lock].
    private var session = 0L
    private var currentSchema: String? = null
    private var currentOptions: RimeOptions? = null
    private var mirrorInput = ""
    private var mirrorChosen = 0

    /** Whether composers may type through RIME right now. */
    val ready: Boolean get() = started

    /** Whether this build has librime at all, fetched or not; for the licences screen. */
    val libraryShipped: Boolean get() = RimeNative.library.shipped

    val deploying: Boolean get() = deployJob?.isActive == true

    /**
     * Points the runtime at this install and checks, off the main thread,
     * whether RIME can start: storage unlocked, library here, a deploy that
     * matches what is installed. Starts it when it can. Cheap to call again.
     */
    fun prepare(context: Context) {
        // Disabled in custom slim build
    }

    /** Re-reads the disk, after a download, a delete or an import. */
    fun recheck(context: Context) {
        // Disabled in custom slim build
    }

    /**
     * Compiles every installed schema, reporting each through [status], then
     * starts the session on the result. The library must be here: the caller
     * fetches it first. Runs on [scope]; the returned job finishes when it does.
     */
    fun deploy(context: Context): Job {
        deployJob?.takeIf { it.isActive }?.let { return it }
        prepare(context)
        val job = scope.launch { deployNow() }
        deployJob = job
        return job
    }

    private fun deployNow() {
        // Disabled in custom slim build
    }

    /** Stops librime and drops the session; the composers fall back to the built-in ones. */
    /** Deletes every pack's unpacked files, the imports, the compiled schemas and the user dictionaries. */
    fun deleteAll(context: Context) {
        // Disabled in custom slim build
    }

    /**
     * The candidates of [input] under [schema], or null when RIME cannot
     * answer right now (deploying, not started, the schema gone).
     */
    internal fun menu(schema: String, options: RimeOptions, input: String, limit: Int): Menu? =
        withSession { session ->
            val offset = syncLocked(session, schema, options, input) ?: return@withSession null
            val spans = IntArray(limit + 1)
            val comments = arrayOfNulls<String>(limit)
            val texts = RimeNative.nativeMenu(session, limit, spans, comments) ?: return@withSession null
            val chars = byteToChar(mirrorInput)
            val consumed = IntArray(texts.size) { i ->
                (chars(spans[i + 1]) - offset).coerceIn(1, input.length.coerceAtLeast(1))
            }
            Menu(texts.toList(), consumed, List(texts.size) { i -> comments[i].orEmpty() })
        }

    /**
     * Picks candidate [index] of [input]'s menu, which covered [consumed]
     * input characters, so RIME learns it. Keeps the session on the rest of
     * the input when the pick did not finish it.
     */
    internal fun pick(schema: String, options: RimeOptions, input: String, index: Int, consumed: Int) {
        // Disabled in custom slim build
    }

    private inline fun <T> withSession(block: (Long) -> T): T? {
        if (!started || !lock.tryLock()) return null
        try {
            if (!started || session == 0L) return null
            return block(session)
        } finally {
            lock.unlock()
        }
    }

    /**
     * Brings the session to [input]: the same schema and options, and either
     * the rest of the input it is already working through or [input] afresh.
     * Returns where [input] starts in the session's input, in characters, or
     * null when the schema would not load.
     */
    private fun syncLocked(session: Long, schema: String, options: RimeOptions, input: String): Int? {
        return null
    }

    /** Maps a UTF-8 byte offset into [text] to a character offset. */
    private fun byteToChar(text: String): (Int) -> Int {
        if (text.all { it.code < 0x80 }) return { it.coerceIn(0, text.length) }
        val offsets = IntArray(text.length + 1)
        var bytes = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val width = Character.charCount(cp)
            bytes += when {
                cp < 0x80 -> 1
                cp < 0x800 -> 2
                cp < 0x10000 -> 3
                else -> 4
            }
            for (k in 1..width) offsets[i + k] = bytes
            i += width
        }
        return { byte -> offsets.indexOfFirst { it >= byte }.let { if (it < 0) text.length else it } }
    }
}

/**
 * The switches the keyboard sets on every schema, by RIME option name. They
 * drive RIME's Simplified and Traditional filters, which work inside its menu,
 * before any candidate's span is measured, so a converted candidate still
 * covers exactly the input it did. A schema without a given switch ignores it.
 */
internal data class RimeOptions(val values: Map<String, Boolean>)
