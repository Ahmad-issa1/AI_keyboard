package com.wasimaster.wmkeyboard.core.stickers

import com.wasimaster.wmkeyboard.core.directboot.DirectBoot
import com.wasimaster.wmkeyboard.core.media.MediaMime
import com.wasimaster.wmkeyboard.core.tools.GifItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * User sticker packs, persisted under `filesDir/stickers/`:
 *
 * ```
 * stickers/
 * ├── packs.json                        manifest
 * ├── .originals/<stickerId>.webp       what the edit started from
 * ├── .originals/<stickerId>.mask.png   what it erased
 * ├── .originals/<stickerId>.json       the crop, the border, the brush
 * └── <packId>/<stickerId>.webp|.gif
 * ```
 *
 * `.originals` holds the picture each sticker was made from and the edit that
 * turned it into the sticker, so the editor can re-open the photo with the
 * crop, the erasing and the border still on it instead of the flattened result
 * it produced. It is private to this device: exporting a pack writes the
 * manifest and the files the manifest names ([StickerPackFile.write]), and the
 * config backup's sticker section walks the same list, so neither carries any
 * of it out. It is keyed by sticker id rather than by pack so moving a sticker
 * between packs does not have to move it too.
 *
 * Unlike [com.wasimaster.wmkeyboard.core.snippets.SnippetStore] every mutator
 * writes the manifest immediately: the settings app and the IME each hold their
 * own instance, and an unsaved edit in one would be silently lost when the
 * other reloaded. [stateToken] lets the IME notice a change cheaply (the
 * DictionaryStore pattern) and call [reloadIfChanged] when its panel opens.
 *
 * The store owns the image files. Loading reconciles both directions: manifest
 * entries whose file vanished are dropped, and files or directories nothing
 * references are deleted — that's the recovery path for a crash between
 * writing bytes and writing the manifest.
 */
class StickerPackStore(private var baseDir: File?) {

    @Serializable
    private data class Snapshot(val version: Int = FORMAT_VERSION, val packs: List<StickerPack> = emptyList())

    private val packs = ArrayList<StickerPack>()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var loadedToken = 0L

    init {
        reload()
    }

    companion object {
        @Volatile
        private var shared: StickerPackStore? = null

        /**
         * The one store for this process. The IME and the settings screens run
         * in the same process and both mutate packs, so they must not hold
         * separate in-memory copies of the same file.
         */
        fun get(context: android.content.Context): StickerPackStore =
            shared ?: synchronized(this) {
                shared ?: StickerPackStore(packsDir(context)).also { shared = it }
            }

        /**
         * Re-points the shared store after a direct-boot unlock. Until then it
         * has no directory at all — `filesDir` does not exist that early — and
         * reads as a user with no packs.
         */
        fun attach(context: android.content.Context) {
        // Disabled in custom slim build
    }

        private fun packsDir(context: android.content.Context): File? =
            if (DirectBoot.isUserUnlocked(context)) {
                File(context.applicationContext.filesDir, DIR_NAME)
            } else {
                null
            }

        private const val FORMAT_VERSION = 1
        const val MAX_PACKS = 50
        const val MAX_STICKERS_PER_PACK = 200

        /** Prefix that marks a [GifItem] as coming from a local pack. */
        const val ITEM_PREFIX = "local_"

        /** Directory name under filesDir. */
        const val DIR_NAME = "stickers"

        /** Staging directories an import is still filling; skipped by reconcile. */
        private const val STAGING_PREFIX = ".staging_"

        /**
         * How old a staging directory is before reconcile takes it for one a
         * dead process left. An import stages a pack and waits on the user to
         * pick from it (#965), which can take minutes, never a day.
         */
        private const val STALE_STAGING_MS = 24L * 60 * 60 * 1000

        /** Where the picture behind each sticker is kept, for a later edit. */
        const val ORIGINALS_DIR = ".originals"

        fun newStickerId(): String = "s" + UUID.randomUUID().toString().replace("-", "").take(8)

        /** File name for a sticker; derived, never taken from untrusted input. */
        fun fileNameFor(id: String, mime: String): String = "$id.${MediaMime.extension(mime)}"

        /**
         * The name an edited sticker's file takes: `s1a2b3c4.webp`, then
         * `s1a2b3c4_1.webp`, `_2`, and so on.
         *
         * An edit must not reuse the name. Both the settings grid and the
         * keyboard's sticker panel load these files through one shared image
         * loader with a memory cache and a disk cache, both keyed on the path
         * — so writing new bytes to the old path leaves the old picture on
         * screen in two places until something evicts it. A new name is
         * self-invalidating everywhere at once, and it still derives from the
         * id and the MIME rather than from anything a user supplied.
         */
        fun nextFileName(current: String, id: String, mime: String): String {
        return ""
    }
    }

    // ---- reading -------------------------------------------------------

    @Synchronized
    fun packs(): List<StickerPack> = packs.toList()

    @Synchronized
    fun pack(packId: String?): StickerPack? = packs.firstOrNull { it.id == packId }

    @Synchronized
    fun isEmpty(): Boolean = packs.isEmpty()

    @Synchronized
    fun totalStickers(): Int = packs.sumOf { it.stickers.size }

    /** Absolute file backing [sticker] in [packId]. */
    fun fileFor(packId: String, sticker: CustomSticker): File? =
        baseDir?.let { File(File(it, packId), sticker.fileName) }

    // ---- originals -----------------------------------------------------

    /** Where kept originals live, whether or not anything is in there yet. */
    fun originalsDir(): File? = baseDir?.let { File(it, ORIGINALS_DIR) }

    /**
     * The picture [stickerId] was made from, or null when none was kept — a
     * sticker imported from a pack file, saved from a provider, or added
     * before this app version.
     */
    fun originalFor(stickerId: String): File? =
        originalsDir()?.let { File(it, "$stickerId.webp") }?.takeIf { it.isFile }

    /**
     * The mask a kept edit erased with, or null when that edit erased nothing.
     */
    fun maskFor(stickerId: String): File? =
        originalsDir()?.let { File(it, "$stickerId.mask.png") }?.takeIf { it.isFile }

    /**
     * The edit [stickerId] was last saved with, or null when none was kept.
     * A file that no longer parses is treated as none: a stale edit is worth
     * less than the picture, and the picture is a separate file.
     */
    fun editStateFor(stickerId: String): StickerEditState? {
        return null
    }

    /**
     * Records how [stickerId] was edited, so opening it again resumes that
     * edit. [maskPng] is the erased-parts mask, or null when nothing was
     * erased; passing null deletes any mask kept before.
     */
    fun writeEditState(stickerId: String, state: StickerEditState, maskPng: ByteArray?) {
        // Disabled in custom slim build
    }

    /**
     * Keeps [bytes] as the original behind [stickerId]. Failing to write one
     * costs a later edit its clean starting point and nothing else, so every
     * caller ignores the result.
     */
    private fun writeOriginal(stickerId: String, bytes: ByteArray) {
        // Disabled in custom slim build
    }

    /** Everything kept for a later edit of [stickerId]: picture, mask, state. */
    /**
     * Drops every kept original, mask and edit. The stickers themselves are
     * untouched; they simply re-open as themselves from then on.
     */
    fun clearOriginals() {
        // Disabled in custom slim build
    }

    /** Resolves a `local_…` [GifItem.id] back to its pack and sticker. */
    @Synchronized
    fun findByItemId(itemId: String): Pair<StickerPack, CustomSticker>? {
        return null
    }

    /**
     * Local stickers as grid items. [query] matches the sticker's title, its
     * keywords and the pack name case-insensitively; blank shows everything.
     * [packId] limits the result to one pack (null = all packs, in pack order).
     *
     * Title and keywords are matched as one line rather than field by field,
     * so a query can span both: a sticker saved by an older build as "grumpy"
     * with the tag "cat" has to keep matching "grumpy cat".
     */
    @Synchronized
    fun searchAsGifItems(query: String, packId: String? = null): List<GifItem> {
        return emptyList()
    }

    /**
     * [sticker] as a grid item, the way [searchAsGifItems] would list it, or
     * null when the pack is gone or the store has no directory yet. For the
     * stickers offered while typing (#329), which are found by
     * [StickerTriggerIndex] rather than by a search.
     */
    @Synchronized
    fun asGifItem(packId: String, sticker: CustomSticker): GifItem? {
        return null
    }

    private fun itemId(packId: String, stickerId: String) = "$ITEM_PREFIX${packId}_$stickerId"

    // ---- packs ---------------------------------------------------------

    /** Creates a pack, or returns null when [MAX_PACKS] is already reached. */
    @Synchronized
    fun createPack(name: String, now: Long = System.currentTimeMillis()): StickerPack? {
        return null
    }

    /** Registers a pack whose directory was already filled (import path). */
    @Synchronized
    fun adoptPack(pack: StickerPack): StickerPack? {
        return null
    }

    /** A pack id whose directory doesn't exist yet. */
    @Synchronized
    fun freePackId(now: Long = System.currentTimeMillis()): String {
        return ""
    }

    /** Directory a pack's files live in, created if needed. */
    fun packDir(packId: String): File? =
        baseDir?.let { File(it, packId).apply { mkdirs() } }

    @Synchronized
    fun renamePack(packId: String, name: String) {
        // Disabled in custom slim build
    }

    @Synchronized
    fun deletePack(packId: String) {
        // Disabled in custom slim build
    }

    @Synchronized
    fun reorderPacks(order: List<String>) {
        // Disabled in custom slim build
    }

    // ---- stickers ------------------------------------------------------

    /**
     * Adds a sticker to [packId]. [original] is the picture it was made from,
     * kept for a later edit; pass null when the sticker is its own original
     * (a provider sticker, an imported pack) or when there is nothing to keep.
     */
    @Synchronized
    fun addSticker(
        packId: String,
        processed: ProcessedSticker,
        name: String = "",
        keywords: List<String> = emptyList(),
        now: Long = System.currentTimeMillis(),
        original: ByteArray? = null,
    ): StickerAddResult {
        val index = packs.indexOfFirst { it.id == packId }
        if (index < 0) return StickerAddResult.PackMissing
        if (packs[index].stickers.size >= MAX_STICKERS_PER_PACK) return StickerAddResult.PackFull
        val dir = packDir(packId) ?: return StickerAddResult.WriteFailed
        val id = newStickerId()
        val fileName = fileNameFor(id, processed.mime)
        val written = runCatching {
            val part = File(dir, "$fileName.part")
            part.writeBytes(processed.bytes)
            val target = File(dir, fileName)
            if (!part.renameTo(target)) {
                target.delete()
                if (!part.renameTo(target)) {
                    part.delete()
                    return@runCatching false
                }
            }
            true
        }.getOrDefault(false)
        if (!written) return StickerAddResult.WriteFailed
        original?.let { writeOriginal(id, it) }

        val sticker = CustomSticker(
            id = id,
            fileName = fileName,
            mime = processed.mime,
            name = name.trim(),
            keywords = keywords,
            animated = processed.animated,
            aspectRatio = processed.aspectRatio,
            addedAt = now,
        )
        packs[index] = packs[index].copy(stickers = packs[index].stickers + sticker)
        save()
        return StickerAddResult.Added(sticker)
    }

    /**
     * Replaces the image behind [stickerId] with an edited one, keeping the
     * sticker's id, its search words, when it was added and where it sits in
     * the pack. Its shape comes from [processed] — the editor always emits a
     * square still, and the manifest has to say so.
     *
     * The file is written under a new name and the old one deleted; see
     * [nextFileName] for why. A delete that fails leaves a file the manifest
     * does not name, which [reconcile] sweeps on the next load.
     *
     * The first edit of a sticker with no kept original promotes the picture
     * it is about to replace: an edit is destructive, and the state before it
     * is the best starting point still available. Later edits leave that first
     * original alone, so erasing a background twice cannot eat the photo.
     *
     * [original], when given, replaces the kept original outright: the editor
     * passes the picture it upscaled, which is the sticker's source from then on.
     */
    @Synchronized
    fun replaceStickerImage(
        packId: String,
        stickerId: String,
        processed: ProcessedSticker,
        original: ByteArray? = null,
    ): StickerAddResult {
        val index = packs.indexOfFirst { it.id == packId }
        if (index < 0) return StickerAddResult.PackMissing
        val stickers = packs[index].stickers.toMutableList()
        val at = stickers.indexOfFirst { it.id == stickerId }
        if (at < 0) return StickerAddResult.PackMissing
        val dir = packDir(packId) ?: return StickerAddResult.WriteFailed
        val previous = stickers[at]
        if (original != null) {
            writeOriginal(stickerId, original)
        } else if (!previous.animated && originalFor(stickerId) == null) {
            runCatching { File(dir, previous.fileName).readBytes() }
                .getOrNull()
                ?.let { writeOriginal(stickerId, it) }
        }
        val fileName = nextFileName(previous.fileName, previous.id, processed.mime)
        val written = runCatching {
            val part = File(dir, "$fileName.part")
            part.writeBytes(processed.bytes)
            val target = File(dir, fileName)
            if (!part.renameTo(target)) {
                target.delete()
                if (!part.renameTo(target)) {
                    part.delete()
                    return@runCatching false
                }
            }
            true
        }.getOrDefault(false)
        if (!written) return StickerAddResult.WriteFailed

        if (previous.fileName != fileName) File(dir, previous.fileName).delete()
        val sticker = previous.copy(
            fileName = fileName,
            mime = processed.mime,
            animated = processed.animated,
            aspectRatio = processed.aspectRatio,
        )
        stickers[at] = sticker
        packs[index] = packs[index].copy(stickers = stickers)
        save()
        return StickerAddResult.Added(sticker)
    }

    @Synchronized
    fun removeSticker(packId: String, stickerId: String) {
        // Disabled in custom slim build
    }

    /**
     * Removes every sticker of [stickerIds] from [packId] in one go (#965),
     * with one manifest write rather than one per sticker. Returns how many
     * were removed.
     */
    @Synchronized
    fun removeStickers(packId: String, stickerIds: Set<String>): Int {
        return 0
    }

    @Synchronized
    fun updateSticker(packId: String, stickerId: String, name: String, keywords: List<String>) {
        // Disabled in custom slim build
    }

    /** Moves [stickerId] to the end of [toPackId], carrying its file across. */
    @Synchronized
    fun moveSticker(fromPackId: String, stickerId: String, toPackId: String): Boolean {
        return false
    }

    /**
     * Moves [stickerIds] to the end of [toPackId], in the order they sit in now.
     * Returns how many went, which is short only when that pack fills (#1061).
     */
    @Synchronized
    fun moveStickers(fromPackId: String, stickerIds: Set<String>, toPackId: String): Int =
        pack(fromPackId)?.stickers.orEmpty()
            .filter { it.id in stickerIds }
            .count { moveSticker(fromPackId, it.id, toPackId) }

    /**
     * Copies [stickerIds] to the end of [toPackId], each with an id and a file of
     * its own and whatever is kept for editing it, so changing or deleting one
     * leaves the other alone. Returns how many went (#1061).
     */
    @Synchronized
    fun copyStickers(
        fromPackId: String,
        stickerIds: Set<String>,
        toPackId: String,
        now: Long = System.currentTimeMillis(),
    ): Int {
        return 0
    }

    /** Moves a sticker within its pack by [delta] positions. */
    @Synchronized
    fun reorderSticker(packId: String, stickerId: String, delta: Int) {
        // Disabled in custom slim build
    }

    // ---- persistence ---------------------------------------------------

    private fun manifestFile(): File? = baseDir?.let { File(it, "packs.json") }

    @Synchronized
    fun save() {
        // Disabled in custom slim build
    }

    /**
     * Cheap change signal: the manifest's size and mtime. The IME compares it
     * on panel open instead of re-parsing JSON on every keystroke.
     */
    fun stateToken(): Long = currentToken()

    private fun currentToken(): Long {
        return 0L
    }

    /** Reloads only when the manifest changed on disk. Returns true if it did. */
    @Synchronized
    fun reloadIfChanged(): Boolean {
        return false
    }

    @Synchronized
    /**
     * Points the store at [dir] and re-reads it. Only ever called with a real
     * directory after a null one — the direct-boot unlock.
     */
    fun attach(dir: File?) {
        // Disabled in custom slim build
    }

    fun reload() {
        // Disabled in custom slim build
    }

    /**
     * Makes the manifest and the files on disk agree: entries without a file
     * are dropped, files and directories nothing references are deleted.
     * Staging directories belong to an import in flight and are left alone
     * until they are a day old, and so is the originals directory — its files answer to sticker ids
     * rather than to file names, and are swept by id below.
     */
    /** A directory an import can fill before the pack is registered. */
    fun stagingDir(): File? =
        baseDir?.let { File(it, STAGING_PREFIX + UUID.randomUUID().toString().take(8)).apply { mkdirs() } }

}
