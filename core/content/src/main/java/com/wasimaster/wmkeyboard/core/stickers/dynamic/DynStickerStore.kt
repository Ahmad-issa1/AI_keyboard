package com.wasimaster.wmkeyboard.core.stickers.dynamic

import com.wasimaster.wmkeyboard.core.directboot.DirectBoot
import com.wasimaster.wmkeyboard.core.stickers.StickerArchive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.GZIPInputStream

/**
 * Every dynamic sticker pack on the device.
 *
 * ```
 * filesDir/dynstickers/
 * ├── state.json             favourites, recents, what is switched off
 * ├── packs/<packId>/        one per pack, laid out as a .wmdynstickers zip
 * │   ├── pack.json
 * │   ├── templates/  scenes/  fonts/  images/
 * └── .staging_<id>/         imports in progress
 * ```
 *
 * The built-in pack is read straight from the app's assets
 * (`assets/dynstickers/builtin/`) and never copied: it is read-only, and the
 * builder duplicates a template into a pack of the user's to change it.
 *
 * Same contract as the other stores: one per process (the keyboard and the
 * settings screens share it), mutators write through at once, [revision] is
 * how readers notice, and the directory is null before the first unlock.
 */
class DynStickerStore(
    private var baseDir: File?,
    private val assets: AssetReader,
) {

    /** Reads a file under `assets/dynstickers/`. */
    fun interface AssetReader {
        fun open(path: String): InputStream?
    }

    @Serializable
    data class State(
        val disabledPacks: List<String> = emptyList(),
        val disabledTemplates: List<String> = emptyList(),
        val favourites: List<String> = emptyList(),
        val recents: List<String> = emptyList(),
        /** User pack order; packs not listed follow in the order they were added. */
        val order: List<String> = emptyList(),
    )

    /** A pack as loaded: its manifest and where its files are (null for the built-in one, which is in assets). */
    class Loaded(val meta: DynPackMeta, val dir: File?)

    sealed interface ImportResult {
        data class Imported(val pack: DynPackMeta, val templates: Int, val skipped: Int) : ImportResult

        /** Nothing in the file is a template: no Lottie document with text in it. */
        data object NoTemplates : ImportResult

        data object TooMany : ImportResult

        /** The store is not ready (before the first unlock), or writing failed. */
        data object Failed : ImportResult
    }

    private val packs = LinkedHashMap<String, Loaded>()
    private var state = State()
    private var resolved: List<DynTemplate>? = null

    /**
     * Parsed documents, least recently used first, bounded by their estimated
     * heap ([heapWeight]) rather than by count: a compiled built-in scene is
     * some 400 KB of JSON tree and an imported document can be fifty times
     * that, so the 64 entries this used to keep were 27 MB on a phone that
     * had only scrolled the panel once.
     */
    private val documents = LinkedHashMap<String, CachedDocument>(DOC_INITIAL, LOAD_FACTOR, true)
    private var documentBytes = 0L

    private class CachedDocument(val doc: JsonObject, val weight: Long)

    /** The art library, read when a scene first draws from it; see [ArtLibrary]. */
    private var art: ArtLibrary? = null
    private val artLock = Any()

    private val _revision = MutableStateFlow(0)

    /** Bumped on every change of packs, templates or state. */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    init {
        reload()
    }

    companion object {
        @Volatile
        private var shared: DynStickerStore? = null

        fun get(context: android.content.Context): DynStickerStore =
            shared ?: synchronized(this) {
                val app = context.applicationContext
                shared ?: DynStickerStore(dirFor(app)) { path ->
                    runCatching { app.assets.open("$ASSET_ROOT/$path") }.getOrNull()
                }.also { shared = it }
            }

        /**
         * Lets the shared store's parsed documents and art go, if the process
         * has one; see [release]. Never builds the store just to empty it.
         */
        fun releaseShared() {
            shared?.release()
        }

        /** Re-points the shared store after a direct-boot unlock. */
        fun attach(context: android.content.Context) {
        // Disabled in custom slim build
    }

        private fun dirFor(context: android.content.Context): File? =
            if (DirectBoot.isUserUnlocked(context)) File(context.filesDir, DIR_NAME) else null

        const val DIR_NAME = "dynstickers"
        const val ASSET_ROOT = "dynstickers"
        const val BUILTIN_ID = "builtin"
        private const val BUILTIN_DIR = "builtin"
        private const val ART_DIR = "art"
        private const val PACKS_DIR = "packs"
        private const val STATE_FILE = "state.json"
        private const val STAGING_PREFIX = ".staging_"
        private const val DOC_INITIAL = 16
        private const val LOAD_FACTOR = 0.75f

        /**
         * What the parsed documents may take of the heap together, as
         * [heapWeight] estimates it (some 15% under the real thing, measured
         * over the built-in pack). Small on purpose: a built-in scene compiles
         * again in about a millisecond, a fraction of drawing it.
         */
        private const val DOC_BUDGET_BYTES = 4L * 1024 * 1024

        // Rough heap costs of a kotlinx JSON tree on ART, for [heapWeight]:
        // a JsonObject is its LinkedHashMap and table, each entry a node plus
        // its key string, a JsonArray its ArrayList, a primitive its literal
        // plus the content string (compact, a byte per Latin-1 character).
        private const val OBJECT_BYTES = 96L
        private const val ENTRY_BYTES = 64L
        private const val ARRAY_BYTES = 48L
        private const val SLOT_BYTES = 4L
        private const val PRIMITIVE_BYTES = 48L
        private const val RECENTS = 24
        const val MAX_PACKS = 200
        const val MAX_TEMPLATES = 600
        private const val DAY_MS = 24L * 60 * 60 * 1000

        private const val FONTS_XML = "fonts.xml"
        private const val DOTLOTTIE_MANIFEST = "manifest.json"
        private const val GZIP_0: Byte = 0x1F
        private const val GZIP_1: Byte = -0x75
        private const val MAX_ID = 48
        private const val MAX_DOCUMENT_BYTES = 8 * 1024 * 1024

        private val SAFE_ID = Regex("[^a-z0-9_-]")
        private val VERSION_SUFFIX = Regex("(_still)?_v?\\d+$")
    }

    // ---- reading -------------------------------------------------------

    @Synchronized
    fun packs(): List<DynPackMeta> = packs.values.map { it.meta }

    @Synchronized
    fun pack(id: String): DynPackMeta? = packs[id]?.meta

    @Synchronized
    fun state(): State = state

    /** The pack's directory, or null for the built-in pack (whose files are assets). */
    @Synchronized
    fun packDir(id: String): File? = packs[id]?.dir

    /** Every template, disabled ones included, in pack order. */
    @Synchronized
    fun allTemplates(): List<DynTemplate> {
        return emptyList()
    }

    /** The templates switched on, in packs switched on. */
    @Synchronized
    fun templates(): List<DynTemplate> {
        return emptyList()
    }

    @Synchronized
    fun template(key: String): DynTemplate? = allTemplates().firstOrNull { it.key == key }

    /** [template]'s document, parsed (compiled from its scene when it has no file). Cached. */
    @Synchronized
    fun document(template: DynTemplate): JsonObject? {
        return null
    }

    private fun document(loaded: Loaded, meta: TemplateMeta): JsonObject? {
        return null
    }

    /** Keeps [doc] under [key], letting the least recently used go past the budget. One bigger than all of it is not kept. */
    /** Roughly what [element] takes on the heap as a parsed tree; shared subtrees count once per use. */
    private fun heapWeight(element: JsonElement): Long = when (element) {
        is JsonObject -> element.entries.fold(OBJECT_BYTES) { sum, (k, v) -> sum + ENTRY_BYTES + k.length + heapWeight(v) }
        is JsonArray -> element.fold(ARRAY_BYTES) { sum, v -> sum + SLOT_BYTES + heapWeight(v) }
        is JsonPrimitive -> PRIMITIVE_BYTES + element.content.length
    }

    /**
     * Lets go of everything parsed: the documents and the art library. All of
     * it is read again on demand, at the cost of a parse. The keyboard calls
     * this once nothing on screen draws a dynamic sticker.
     */
    fun release() {
        // Disabled in custom slim build
    }

    /** The scene behind [template], for the builder, or null when it has none. */
    @Synchronized
    fun scene(template: DynTemplate): DynScene? {
        return null
    }

    /** Compiles a scene's JSON with the art library, for [document] and the builder's preview. */
    fun compileScene(text: String, meta: TemplateMeta): SceneToLottie.Compiled? {
        return null
    }

    /** A drawing from the built-in art library. */
    fun artFor(id: String): SceneToLottie.Art? = synchronized(artLock) { artLibrary()?.get(id) }

    /** Every art id, for the builder's picker. */
    fun artIds(): List<String> = synchronized(artLock) { artLibrary()?.ids?.sorted().orEmpty() }

    /** Under [artLock]. */
    private fun artLibrary(): ArtLibrary? {
        return null
    }

    /** A font file a pack carries, by family or by file name; null when it carries none. */
    @Synchronized
    fun fontFile(packId: String, family: String): File? {
        return null
    }

    /** The bytes of a picture a template uses, from its pack's `images/` (or the built-in assets). */
    @Synchronized
    fun imageBytes(packId: String, name: String): ByteArray? {
        return null
    }

    private fun readText(loaded: Loaded, path: String): String? = readBytes(loaded, path)?.decodeToString()

    private fun readBytes(loaded: Loaded, path: String): ByteArray? {
        return null
    }

    // ---- state -----------------------------------------------------------

    @Synchronized
    fun setPackEnabled(packId: String, enabled: Boolean) =
        updateState { it.copy(disabledPacks = toggle(it.disabledPacks, packId, !enabled)) }

    @Synchronized
    fun setTemplateEnabled(key: String, enabled: Boolean) =
        updateState { it.copy(disabledTemplates = toggle(it.disabledTemplates, key, !enabled)) }

    @Synchronized
    fun setFavourite(key: String, favourite: Boolean) =
        updateState { it.copy(favourites = toggle(it.favourites, key, favourite)) }

    /** Moves [key] to the front of the recently sent list. */
    @Synchronized
    fun noteSent(key: String) = updateState { it.copy(recents = (listOf(key) + it.recents.filter { r -> r != key }).take(RECENTS)) }

    @Synchronized
    fun setPackOrder(ids: List<String>) = updateState { it.copy(order = ids) }

    private fun toggle(list: List<String>, key: String, present: Boolean): List<String> =
        if (present) (list.filter { it != key } + key) else list.filter { it != key }

    private fun updateState(change: (State) -> State) {
        // Disabled in custom slim build
    }

    // ---- importing -------------------------------------------------------

    /**
     * Imports a zip: our own `.wmdynstickers`, a template set's document or
     * font zip, or a dotLottie file. [replaceId] overwrites that pack (a feed
     * or addon update); otherwise a pack of the same id from the same source
     * is replaced and anything else gets a fresh id.
     */
    @Synchronized
    fun importArchive(
        input: InputStream,
        source: PackSource,
        fallbackName: String,
        feedId: String? = null,
        sourceUrl: String? = null,
        replaceId: String? = null,
    ): ImportResult = importArchives(listOf(input), source, fallbackName, feedId, sourceUrl, replaceId)

    /**
     * Imports several zips as one pack: what a feed whose documents and fonts
     * come in separate zips downloads.
     */
    @Synchronized
    fun importArchives(
        inputs: List<InputStream>,
        source: PackSource,
        fallbackName: String,
        feedId: String? = null,
        sourceUrl: String? = null,
        replaceId: String? = null,
    ): ImportResult {
        val base = baseDir ?: return ImportResult.Failed
        val staging = File(base, STAGING_PREFIX + UUID.randomUUID().toString().take(8)).apply { mkdirs() }
        try {
            val files = LinkedHashMap<String, File>()
            val texts = HashMap<String, String>()
            inputs.forEachIndexed { i, input ->
                val part = File(staging, "z$i").apply { mkdirs() }
                val unpacked = StickerArchive.unpack(input, part, setOf(DynPackFile.MANIFEST, FONTS_XML, DOTLOTTIE_MANIFEST))
                files.putAll(unpacked.files)
                unpacked.texts.forEach { (k, v) -> texts.putIfAbsent(k, v) }
            }
            val ours = texts[DynPackFile.MANIFEST]?.let(DynPackFile::readManifest)
            return if (ours != null) {
                adoptOurs(ours, files, source, feedId, sourceUrl, replaceId)
            } else {
                adoptLoose(files, texts[FONTS_XML], fallbackName, source, feedId, sourceUrl, replaceId)
            }
        } finally {
            staging.deleteRecursively()
        }
    }

    /**
     * Imports one document: a Lottie `.json`, or a gzipped one (`.tgs`).
     * Into [intoPackId] when given, else into a new pack named after the file.
     */
    @Synchronized
    fun importDocument(bytes: ByteArray, fileName: String, intoPackId: String? = null): ImportResult {
        val text = (if (isGzip(bytes)) gunzip(bytes) else bytes)?.decodeToString() ?: return ImportResult.NoTemplates
        val doc = LottieDoc.parse(text) ?: return ImportResult.NoTemplates
        val id = templateId(fileName.substringBeforeLast('.'))
        val meta = metaFor(doc, id, "${DynPackFile.TEMPLATES_DIR}/$id.json") ?: return ImportResult.NoTemplates
        val pack = intoPackId?.let { packs[it] }?.takeIf { it.meta.source == PackSource.USER }
            ?: createPackInternal(fileName.substringBeforeLast('.').ifBlank { "Templates" }) ?: return ImportResult.Failed
        val saved = saveTemplateInternal(pack.meta.id, meta, LottieDoc.encode(doc), null) ?: return ImportResult.Failed
        return ImportResult.Imported(packs.getValue(pack.meta.id).meta.takeIf { saved.id.isNotEmpty() } ?: pack.meta, 1, 0)
    }

    private fun adoptOurs(
        manifest: DynPackMeta,
        files: Map<String, File>,
        source: PackSource,
        feedId: String?,
        sourceUrl: String?,
        replaceId: String?,
    ): ImportResult {
        val id = targetId(manifest.id, source, replaceId) ?: return ImportResult.TooMany
        val dir = freshDir(id) ?: return ImportResult.Failed
        fun bring(path: String): Boolean {
            val from = lookup(files, path) ?: return false
            val to = DynPackFile.resolve(dir, path) ?: return false
            to.parentFile?.mkdirs()
            from.copyTo(to, overwrite = true)
            return true
        }
        var skipped = 0
        val templates = ArrayList<TemplateMeta>()
        for (template in manifest.templates.take(MAX_TEMPLATES)) {
            val hasDoc = template.file.isNotBlank() && bring(template.file)
            val hasScene = template.scene?.let(::bring) == true
            if (!hasDoc && !hasScene) {
                skipped++
                continue
            }
            var meta = template.copy(scene = template.scene.takeIf { hasScene }, file = template.file.takeIf { hasDoc }.orEmpty())
            if (meta.slots.isEmpty() && hasDoc) {
                val doc = DynPackFile.resolve(dir, meta.file)?.readText()?.let(LottieDoc::parse)
                if (doc != null) metaFor(doc, meta.id, meta.file)?.let { derived -> meta = mergeDerived(meta, derived) }
            }
            templates += meta
        }
        val fonts = manifest.fonts.filter { bring(it.file) }
        files.keys.filter { it.startsWith(DynPackFile.IMAGES_DIR + "/") }.forEach { bring(it) }
        if (templates.isEmpty()) {
            dir.deleteRecursively()
            return ImportResult.NoTemplates
        }
        val meta = manifest.copy(
            id = id,
            name = manifest.name.ifBlank { id },
            templates = templates,
            fonts = fonts,
            source = source,
            feedId = feedId,
            sourceUrl = sourceUrl,
            updatedAt = System.currentTimeMillis(),
        )
        return commit(id, dir, meta, skipped)
    }

    private fun adoptLoose(
        files: Map<String, File>,
        fontsXml: String?,
        name: String,
        source: PackSource,
        feedId: String?,
        sourceUrl: String?,
        replaceId: String?,
    ): ImportResult {
        val id = targetId(templateId(name).ifBlank { "pack" }, source, replaceId) ?: return ImportResult.TooMany
        val dir = freshDir(id) ?: return ImportResult.Failed
        val templates = ArrayList<TemplateMeta>()
        var skipped = 0
        val families = HashMap<String, String>()
        fontsXml?.let { FontsXml.parse(it) }?.forEach { (family, list) -> list.forEach { families.putIfAbsent(it.lowercase(), family) } }
        val fonts = ArrayList<PackFont>()
        val takenIds = HashSet<String>()
        for ((entry, file) in files) {
            val tail = StickerArchive.tailOf(entry)
            val lower = tail.lowercase()
            when {
                lower.endsWith(".json") && lower != DOTLOTTIE_MANIFEST -> {
                    if (templates.size >= MAX_TEMPLATES) {
                        skipped++
                        continue
                    }
                    val bytes = file.readBytes()
                    val text = (if (isGzip(bytes)) gunzip(bytes) else bytes)?.decodeToString()
                    val doc = text?.let(LottieDoc::parse)
                    var templateId = templateId(tail.substringBeforeLast('.'))
                    var n = 2
                    while (!takenIds.add(templateId)) templateId = "${templateId(tail.substringBeforeLast('.'))}_${n++}"
                    val path = "${DynPackFile.TEMPLATES_DIR}/$templateId.json"
                    val meta = doc?.let { metaFor(it, templateId, path) }
                    if (meta == null) {
                        skipped++
                        continue
                    }
                    DynPackFile.resolve(dir, path)?.let { target ->
                        target.parentFile?.mkdirs()
                        target.writeText(LottieDoc.encode(doc))
                        templates += meta
                    }
                }
                lower.endsWith(".ttf") || lower.endsWith(".otf") -> {
                    val clean = safeFileName(tail)
                    val path = "${DynPackFile.FONTS_DIR}/$clean"
                    DynPackFile.resolve(dir, path)?.let { target ->
                        target.parentFile?.mkdirs()
                        file.copyTo(target, overwrite = true)
                        val family = families[lower] ?: tail.substringBeforeLast('.').substringBefore('-')
                        fonts += PackFont(family = family, file = path, style = tail.substringBeforeLast('.').substringAfter('-', ""))
                        // Also under the file's own name, which is what a document's fName often is.
                        val own = tail.substringBeforeLast('.')
                        if (!own.equals(family, ignoreCase = true)) fonts += PackFont(family = own, file = path)
                    }
                }
                lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") -> {
                    DynPackFile.resolve(dir, "${DynPackFile.IMAGES_DIR}/${safeFileName(tail)}")?.let { target ->
                        target.parentFile?.mkdirs()
                        file.copyTo(target, overwrite = true)
                    }
                }
            }
        }
        if (templates.isEmpty()) {
            // A fonts-only zip on its own is not a pack.
            dir.deleteRecursively()
            return ImportResult.NoTemplates
        }
        val meta = DynPackMeta(
            id = id,
            name = name.ifBlank { id },
            templates = templates.sortedBy { it.name.lowercase() },
            fonts = fonts,
            source = source,
            feedId = feedId,
            sourceUrl = sourceUrl,
            updatedAt = System.currentTimeMillis(),
        )
        return commit(id, dir, meta, skipped)
    }

    /**
     * A manifest entry for a document: its rules from `customProps`, or read
     * off its text layers. Null when it has no text layer at all (an
     * animation, not a template).
     */
    fun metaFor(doc: JsonObject, id: String, path: String): TemplateMeta? {
        return null
    }

    private fun mergeDerived(meta: TemplateMeta, derived: TemplateMeta): TemplateMeta = meta.copy(
        slots = derived.slots,
        photos = meta.photos.ifEmpty { derived.photos },
        match = if (meta.match == DynMatch()) derived.match else meta.match,
        altText = meta.altText.ifBlank { derived.altText },
    )

    private fun commit(id: String, dir: File, meta: DynPackMeta, skipped: Int): ImportResult {
        val manifest = File(dir, DynPackFile.MANIFEST)
        if (!writeAtomically(manifest, DynPackFile.writeManifest(meta))) {
            dir.deleteRecursively()
            return ImportResult.Failed
        }
        // Swap the staged directory in for any old copy of the pack.
        val packsDir = packsDir() ?: return ImportResult.Failed
        val target = File(packsDir, id)
        val old = if (target.exists()) File(packsDir, ".old_$id").also { target.renameTo(it) } else null
        if (!dir.renameTo(target)) {
            dir.copyRecursively(target, overwrite = true)
            dir.deleteRecursively()
        }
        old?.deleteRecursively()
        packs[id] = Loaded(meta, target)
        if (id !in state.order) state = state.copy(order = state.order + id)
        saveState()
        invalidate(id)
        return ImportResult.Imported(meta, meta.templates.size, skipped)
    }

    /** The id an import lands under, or null when the pack limit is reached. */
    private fun targetId(wanted: String, source: PackSource, replaceId: String?): String? {
        return null
    }

    /** A new empty staging directory a pack is assembled in before it replaces the old one. */
    private fun freshDir(id: String): File? {
        return null
    }

    private fun lookup(files: Map<String, File>, path: String): File? =
        files[path] ?: files.entries.firstOrNull { it.key.endsWith("/$path") }?.value
            ?: files.entries.firstOrNull { StickerArchive.tailOf(it.key) == path.substringAfterLast('/') }?.value

    // ---- editing (the builder) ------------------------------------------

    /** A new empty pack of the user's own. */
    @Synchronized
    fun createPack(name: String): DynPackMeta? = createPackInternal(name)?.meta

    private fun createPackInternal(name: String): Loaded? {
        return null
    }

    /**
     * Writes a template into a user pack: its document (compiled from the
     * scene when there is one) and its scene. Replaces a template with the
     * same id. Returns the entry as saved.
     */
    @Synchronized
    fun saveTemplate(packId: String, meta: TemplateMeta, document: String?, scene: String?): TemplateMeta? =
        saveTemplateInternal(packId, meta, document, scene)

    private fun saveTemplateInternal(packId: String, meta: TemplateMeta, document: String?, scene: String?): TemplateMeta? {
        return null
    }

    /** Copies a picture into a user pack's `images/`, returning the name a scene refers to it by. */
    @Synchronized
    fun addImage(packId: String, bytes: ByteArray, extension: String): String? {
        return null
    }

    @Synchronized
    fun deleteTemplate(packId: String, templateId: String): Boolean {
        return false
    }

    /**
     * Copies a template (from any pack, the built-in one included) into a
     * user pack, document and scene both, under a new id.
     */
    @Synchronized
    fun duplicateTemplate(key: String, intoPackId: String): TemplateMeta? {
        return null
    }

    @Synchronized
    fun renamePack(packId: String, name: String): Boolean {
        return false
    }

    @Synchronized
    fun reorderTemplates(packId: String, ids: List<String>): Boolean {
        return false
    }

    @Synchronized
    fun deletePack(packId: String): Boolean {
        return false
    }

    /** The packs a feed downloaded, for refreshing or removing it. */
    @Synchronized
    fun packsOfFeed(feedId: String): List<DynPackMeta> = packs.values.map { it.meta }.filter { it.feedId == feedId }

    /** Writes a pack as a `.wmdynstickers` zip. The built-in pack cannot be exported (its scenes ship in the app). */
    @Synchronized
    fun export(packId: String, out: OutputStream): Boolean {
        return false
    }

    private fun invalidate(packId: String) {
        // Disabled in custom slim build
    }

    // ---- persistence -------------------------------------------------------

    private fun packsDir(): File? = baseDir?.let { File(it, PACKS_DIR).apply { mkdirs() } }

    @Synchronized
    fun attach(dir: File?) {
        // Disabled in custom slim build
    }

    @Synchronized
    fun reload() {
        // Disabled in custom slim build
    }

    /** Staging directories an interrupted import left behind, once they are a day old. */
    private fun saveState() {
        // Disabled in custom slim build
    }

    private fun writeAtomically(file: File, text: String): Boolean = runCatching {
        file.parentFile?.mkdirs()
        val part = File(file.parentFile, file.name + ".part")
        part.writeText(text)
        if (!part.renameTo(file)) {
            file.delete()
            part.renameTo(file)
        }
        true
    }.getOrDefault(false)

    private fun templateId(raw: String): String =
        raw.trim().lowercase().replace(' ', '_').replace(SAFE_ID, "").take(MAX_ID)

    private fun safeFileName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.').ifEmpty { "file" }

    private fun isGzip(bytes: ByteArray) = bytes.size > 2 && bytes[0] == GZIP_0 && bytes[1] == GZIP_1

    private fun gunzip(bytes: ByteArray): ByteArray? = runCatching {
        GZIPInputStream(ByteArrayInputStream(bytes)).use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_DOCUMENT_BYTES) return@runCatching null
            }
            out.toByteArray()
        }
    }.getOrNull()

}
