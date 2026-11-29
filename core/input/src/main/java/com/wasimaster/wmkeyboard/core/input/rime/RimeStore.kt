package com.wasimaster.wmkeyboard.core.input.rime

import com.wasimaster.wmkeyboard.core.input.composer.CjkDictPack
import com.wasimaster.wmkeyboard.core.input.composer.CjkDictStore
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * RIME's files on the device, all under `filesDir/rime/`:
 *
 * - `shared/`: the shared data directory librime reads schemas from. Every
 *   installed pack and every imported schema zip is unpacked into it.
 * - `user/`: librime's user directory: the user dictionaries it learns into
 *   (`*.userdb`), `installation.yaml`, the generated `default.custom.yaml`
 *   and the compiled schemas under `build/`.
 * - `owners/<owner>.files`: which files of `shared/` each pack or import put
 *   there, first line its source's SHA-256, so removing one takes only its
 *   own files and a pack is unpacked again only when its bytes changed.
 * - `deployed`: what the last deploy compiled, first line the [desiredToken]
 *   it was for, then one schema id per line.
 *
 * Credential-protected storage on purpose: the user dictionary is the
 * user's typing. Before the first unlock none of this can be read, and the
 * keyboard types through the built-in composers until it can.
 */
object RimeStore {

    /** Owners of downloaded catalog packs are their pack id; imports carry this prefix. */
    private const val IMPORT_PREFIX = "import-"

    /** Files a pack may not put down: the generated configuration is ours. */
    private val RESERVED = setOf("default.custom.yaml", "installation.yaml", "user.yaml")

    /** An imported zip expanding to more than this is refused. */
    private const val MAX_IMPORT_BYTES = 512L * 1024 * 1024

    /** RIME's compiled output, relative to [root]. */
    private const val BUILD_PREFIX = "user/build/"

    fun root(filesDir: File) = File(filesDir, "rime")
    fun sharedDir(filesDir: File) = File(root(filesDir), "shared")
    fun userDir(filesDir: File) = File(root(filesDir), "user")
    private fun ownersDir(filesDir: File) = File(root(filesDir), "owners")
    private fun deployedFile(filesDir: File) = File(root(filesDir), "deployed")

    /** The catalog packs whose verified download is on the device. */
    fun downloaded(filesDir: File): List<CjkDictPack> =
        RimeSchemaCatalog.packs.filter { CjkDictStore.isDownloaded(filesDir, it) }

    /**
     * What the user made in RIME, relative to [root]: the words it learned
     * (`user/`) and the zips they imported, with their manifests. The one part
     * no download gives back (#1045). The catalog packs stay out, and so does
     * `user/build/`: a deploy compiles it from the sources, it runs to tens of
     * megabytes, and walked first it used up the budget before the `.userdb`
     * directories, which nothing rebuilds, were reached (#1072). An empty LevelDB
     * `LOCK` comes back by itself.
     */
    fun userLayer(filesDir: File): List<String> {
        return emptyList()
    }

    /** Writes back one file of [userLayer]; anything else, or outside [root], is refused. */
    fun restoreUserLayer(filesDir: File, relative: String, bytes: ByteArray): Boolean {
        return false
    }

    /** Names of the user's imported schema zips, as imported. */
    fun imports(filesDir: File): List<String> =
        ownersDir(filesDir).listFiles().orEmpty()
            .map { it.name.removeSuffix(".files") }
            .filter { it.startsWith(IMPORT_PREFIX) }
            .map { it.removePrefix(IMPORT_PREFIX) }
            .sorted()

    /**
     * What a deploy now would compile from: the downloaded packs by checksum
     * and the imports by their manifests. A deploy records it, and the engine
     * is ready only while the recorded one still matches.
     */
    fun desiredToken(filesDir: File): String {
        return ""
    }

    /** The token and schema ids of the last deploy, or null when there was none. */
    fun deployed(filesDir: File): Pair<String, List<String>>? {
        return null
    }

    internal fun recordDeploy(filesDir: File, token: String, schemas: List<String>) {
        // Disabled in custom slim build
    }

    internal fun clearDeploy(filesDir: File) {
        deployedFile(filesDir).delete()
    }

    /**
     * Brings `shared/` in line with what is installed: unpacks each
     * downloaded pack whose recorded checksum differs, and removes the files
     * of packs no longer downloaded. Imports are unpacked when imported, so
     * they are left as they are.
     */
    internal fun syncShared(filesDir: File) {
        // Disabled in custom slim build
    }

    /** The result of [import]: the schema ids it brought, and files it left out. */
    data class Imported(val name: String, val schemas: List<String>, val skipped: List<String>)

    /**
     * Installs a schema zip of the user's own: the files under the folder
     * that holds its `*.schema.yaml`, wherever that folder is inside the zip.
     * A file a catalog pack already put down is not replaced (the schemas
     * that pack serves depend on it), and neither is RIME's configuration.
     * Throws [IOException] for a zip with no schema in it.
     */
    fun import(filesDir: File, zip: File, displayName: String): Imported {
        val name = displayName.substringAfterLast('/').removeSuffix(".zip").replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "schema" }
        val root = ZipFile(zip).use { file ->
            val schema = file.entries().asSequence().map { it.name }
                .filter { it.endsWith(".schema.yaml") && !it.contains("__MACOSX") }
                .minByOrNull { it.count { c -> c == '/' } }
                ?: throw IOException("no .schema.yaml in $displayName")
            schema.substringBeforeLast('/', "")
        }
        removeOwner(filesDir, IMPORT_PREFIX + name)
        val taken = ownersDir(filesDir).listFiles().orEmpty()
            .filterNot { it.name.startsWith(IMPORT_PREFIX) }
            .flatMap { it.readLines().drop(1) }
            .toSet()
        val skipped = ArrayList<String>()
        val files = unpack(zip, sharedDir(filesDir).apply { mkdirs() }, root, MAX_IMPORT_BYTES, RESERVED + "default.yaml") { path ->
            (path in taken).also { if (it) skipped += path }
        }
        writeOwner(filesDir, IMPORT_PREFIX + name, sha256(zip), files)
        val schemas = files.filter { '/' !in it && it.endsWith(".schema.yaml") }
            .mapNotNull { schemaId(File(sharedDir(filesDir), it)) }
        return Imported(name, schemas, skipped)
    }

    /** Removes an imported zip's files. */
    fun removeImport(filesDir: File, name: String) {
        // Disabled in custom slim build
    }

    /** The schema files to compile, top level of `shared/`, by name for a stable order. */
    internal fun schemaFiles(filesDir: File): List<File> =
        sharedDir(filesDir).listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(".schema.yaml") }
            .sortedBy { it.name }

    /**
     * The id a schema file declares (`schema: schema_id: …`), read without a
     * YAML parser: the key is always near the top and on its own line.
     */
    fun schemaId(file: File): String? = file.useLines { lines ->
        lines.take(LINES_TO_SCAN).firstNotNullOfOrNull { line ->
            SCHEMA_ID.find(line)?.groupValues?.get(1)?.trim('"', '\'')
        }
    } ?: file.name.removeSuffix(".schema.yaml").takeIf { it.isNotBlank() }

    /** The display name a schema file declares (`name: …`), if any. */
    fun schemaName(file: File): String? = file.useLines { lines ->
        lines.take(LINES_TO_SCAN).firstNotNullOfOrNull { line ->
            SCHEMA_NAME.find(line)?.groupValues?.get(1)?.trim()?.trim('"', '\'')?.takeIf(String::isNotBlank)
        }
    }

    private const val LINES_TO_SCAN = 40
    private val SCHEMA_ID = Regex("""^\s+schema_id:\s*(\S+)""")
    private val SCHEMA_NAME = Regex("""^\s+name:\s*(.+?)\s*(#.*)?$""")

    /**
     * Writes `user/default.custom.yaml`, putting every compiled schema in the
     * schema list, so librime lists the user's imports as well as the packs'.
     */
    internal fun writeSchemaList(filesDir: File, schemas: List<String>) {
        // Disabled in custom slim build
    }

    /** Wipes everything, user dictionaries included: what "delete all" means. */
    fun deleteAll(filesDir: File) {
        // Disabled in custom slim build
    }

    /** Bytes on disk, for the storage screen. */
    fun size(filesDir: File): Long = root(filesDir).walkBottomUp().filter(File::isFile).sumOf(File::length)

    private fun ownerFile(filesDir: File, owner: String) = File(ownersDir(filesDir), "$owner.files")

    private fun writeOwner(filesDir: File, owner: String, sha: String, files: List<String>) {
        // Disabled in custom slim build
    }

    /** Deletes an owner's files that no other owner also lists, then its manifest. */
    private fun removeOwner(filesDir: File, owner: String) {
        // Disabled in custom slim build
    }

    /**
     * Extracts the files of [zip] under [root] into [dest], refusing any
     * entry that would land outside it. Returns the paths written, relative
     * to [dest]. [skip] names leaf files never written; [veto] can refuse a
     * path too.
     */
    private fun unpack(
        zip: File,
        dest: File,
        root: String,
        maxBytes: Long,
        skip: Set<String>,
        veto: (String) -> Boolean = { false },
    ): List<String> {
        return emptyList()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun sha256(file: File): String {
        return ""
    }
}
