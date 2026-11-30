package com.wasimaster.wmkeyboard.core.media.gallery

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore

/**
 * The phone's photos and videos, as the gallery tool lists them (#708).
 *
 * One MediaStore table, `Files`, filtered to pictures and videos, so a mixed
 * album pages in one query instead of two merged ones. Every call blocks and
 * belongs on a background thread; every call answers empty rather than
 * throwing when the permission is missing or a store misbehaves, because the
 * panel's job then is to say so, not to crash the keyboard.
 */
object GalleryStore {

    /** How the read permission stands. */
    enum class Access {
        /** The whole library. */
        FULL,

        /** Android 14's "Select photos": only what the user picked for this app. */
        PARTIAL,
        NONE,
    }

    fun access(context: Context): Access {
        fun has(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> when {
                has(Manifest.permission.READ_MEDIA_IMAGES) || has(Manifest.permission.READ_MEDIA_VIDEO) -> Access.FULL
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    has(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> Access.PARTIAL
                else -> Access.NONE
            }
            has(Manifest.permission.READ_EXTERNAL_STORAGE) -> Access.FULL
            else -> Access.NONE
        }
    }

    /** Whether videos can be listed: on Android 13 and up they are a grant of their own. */
    fun canReadVideos(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
            (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    context.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
                    PackageManager.PERMISSION_GRANTED
                )

    /**
     * Android 13 and up with photos allowed but videos not: the library lists
     * pictures only. Granting photos for another feature (screenshots in the
     * clipboard) leaves a phone here.
     */
    fun videosWithheld(context: Context): Boolean {
        return false
    }

    private val filesUri: Uri = MediaStore.Files.getContentUri("external")

    private val dateColumn: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.MediaColumns.DATE_TAKEN else "datetaken"

    /**
     * Newest first, by when the picture was taken and, for one with no such
     * date, when it reached the phone (#860). A PNG saved from a browser, a
     * sticker or an edited copy carries no EXIF date, so its `datetaken` is
     * NULL, and SQLite sorts NULL after every date: ordered on the column
     * alone, the picture saved a minute ago landed at the bottom of Recents.
     * `date_added` is in seconds and `datetaken` in milliseconds.
     */
    private val newestFirst: String
        get() = "COALESCE($dateColumn, ${MediaStore.MediaColumns.DATE_ADDED} * 1000) DESC, " +
            "${MediaStore.Files.FileColumns._ID} DESC"

    private val projection: Array<String>
        get() = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_ADDED)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(dateColumn)
            add(ORIENTATION)
            add(DURATION)
            add(BUCKET_ID)
            add(BUCKET_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) add(MediaStore.MediaColumns.IS_FAVORITE)
        }.toTypedArray()

    // Spelled out rather than taken from MediaColumns: below API 29 these live
    // on the per-type column interfaces only, though the columns are there.
    private const val ORIENTATION = "orientation"
    private const val DURATION = "duration"
    private const val BUCKET_ID = "bucket_id"
    private const val BUCKET_NAME = "bucket_display_name"
    private const val RELATIVE_PATH = "relative_path"
    private const val DATA = "_data"

    /** The WHERE that keeps the `Files` table to pictures, and videos when [videos]. */
    private fun typeClause(videos: Boolean): String {
        return ""
    }

    /** The folder test for the two folder-shaped collections, on any API level. */
    private fun pathClause(vararg fragments: String): String = fragments.joinToString(" OR ") { fragment ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "$RELATIVE_PATH LIKE '%$fragment%' OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%$fragment%'"
        } else {
            "$DATA LIKE '%$fragment%'"
        }
    }

    /**
     * The SQL for one album under one filter, with its arguments. Built
     * separately from the query so the rules can be read in one place.
     */
    fun selection(
        album: GalleryAlbum,
        filter: GalleryFilter,
        videos: Boolean,
        sentIds: List<Long>,
        hiddenFolders: Set<String> = emptySet(),
    ): Pair<String, Array<String>> {
        val parts = mutableListOf(typeClause(videos))
        val args = mutableListOf<String>()
        // Folders the user took out of the gallery (#970), by bucket id: gone
        // from every album, Recents and Favorites included, not just their own.
        if (hiddenFolders.isNotEmpty()) {
            parts += "$BUCKET_ID NOT IN (${hiddenFolders.joinToString(",") { "?" }})"
            args += hiddenFolders
        }
        when (filter) {
            GalleryFilter.ALL -> Unit
            GalleryFilter.PHOTOS -> parts += "${MediaStore.Files.FileColumns.MEDIA_TYPE}=" +
                "${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE} AND ${MediaStore.MediaColumns.MIME_TYPE}<>'image/gif'"
            GalleryFilter.VIDEOS -> parts += "${MediaStore.Files.FileColumns.MEDIA_TYPE}=" +
                "${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO}"
            GalleryFilter.GIFS -> parts += "${MediaStore.MediaColumns.MIME_TYPE}='image/gif'"
        }
        when (album.kind) {
            AlbumKind.RECENTS -> Unit
            AlbumKind.FAVORITES -> parts += if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                "${MediaStore.MediaColumns.IS_FAVORITE}=1"
            } else {
                "0"
            }
            AlbumKind.VIDEOS -> parts += "${MediaStore.Files.FileColumns.MEDIA_TYPE}=" +
                "${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO}"
            AlbumKind.GIFS -> parts += "${MediaStore.MediaColumns.MIME_TYPE}='image/gif'"
            AlbumKind.SCREENSHOTS -> parts += pathClause("screenshot", "screen_shot", "screen-shot")
            AlbumKind.CAMERA -> parts += pathClause("DCIM/Camera")
            AlbumKind.SENT -> {
                val ids = sentIds.take(MAX_SENT_QUERY)
                parts += if (ids.isEmpty()) "0" else "${MediaStore.Files.FileColumns._ID} IN (${ids.joinToString(",")})"
            }
            AlbumKind.BUCKET -> {
                parts += "$BUCKET_ID=?"
                args += album.id
            }
            // On the user's server, not in MediaStore: the keyboard pages those itself.
            AlbumKind.IMMICH, AlbumKind.IMMICH_ALBUM -> parts += "0"
        }
        return parts.joinToString(" AND ") { "($it)" } to args.toTypedArray()
    }

    private const val MAX_SENT_QUERY = 500

    /**
     * One page of an album, newest first. [sentIds] is the keyboard's own
     * send history, used by [AlbumKind.SENT], which keeps its own order: the
     * most recent send first rather than the newest photo.
     */
    fun page(
        context: Context,
        album: GalleryAlbum,
        filter: GalleryFilter,
        offset: Int,
        limit: Int,
        videos: Boolean,
        sentIds: List<Long> = emptyList(),
        hiddenFolders: Set<String> = emptySet(),
    ): List<GalleryItem> {
        return emptyList()
    }

    /**
     * The ids of every file in an album whose name [name] matches (#1638),
     * in the order [page] lists the album in. The whole album is looked
     * through, not the pages read so far; [byIds] reads the rows to show.
     *
     * [keepOn] is asked as the names are read: false ends it there, with
     * whatever was found, for a search that has been replaced.
     *
     * A provider that refuses the narrowed query is asked for the whole album
     * instead. [name] checks every row either way, so it finds the same files,
     * and a refusal does not look like a search with no match.
     */
    fun idsNamed(
        context: Context,
        name: NameMatch,
        album: GalleryAlbum,
        filter: GalleryFilter,
        videos: Boolean,
        sentIds: List<Long> = emptyList(),
        hiddenFolders: Set<String> = emptySet(),
        keepOn: () -> Boolean = { true },
    ): List<Long> {
        return emptyList()
    }

    /** Rows by id, in the order given; ids that no longer exist are left out. */
    fun byIds(context: Context, ids: List<Long>): List<GalleryItem> {
        return emptyList()
    }

    /**
     * Every album worth listing: the tool's collections that have something
     * in them, then the phone's folders, biggest first. One pass over a few
     * columns of the whole library, which is a few tens of milliseconds even
     * on a library of tens of thousands.
     */
    fun albums(
        context: Context,
        videos: Boolean,
        sentIds: List<Long>,
        hiddenFolders: Set<String> = emptySet(),
    ): List<GalleryAlbum> {
        return emptyList()
    }

    /**
     * The folder a library photo lives in, as MediaStore spells it
     * ("DCIM/Camera/"), when a new picture may be written there too: Android
     * takes new pictures only under DCIM and Pictures. Null otherwise, and
     * below Android 10, where folders are not the store's to say.
     */
    fun pictureFolderOf(context: Context, item: GalleryItem): String? {
        return null
    }

    /** The content URI of one row, under its own type's table so other apps can read it. */
    fun uriOf(id: Long, kind: GalleryKind): Uri = ContentUris.withAppendedId(
        if (kind == GalleryKind.VIDEO) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        },
        id,
    )

    /**
     * Calls [onChange] on the main thread when the library changes: a photo
     * taken, one deleted, a folder synced. Unregister with [stopWatching].
     */
    fun watch(context: Context, onChange: () -> Unit): ContentObserver {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = onChange()
        }
        runCatching { context.contentResolver.registerContentObserver(filesUri, true, observer) }
        return observer
    }

    fun stopWatching(context: Context, observer: ContentObserver) {
        // Disabled in custom slim build
    }

    private const val PAGE_CAPACITY = 512

    private fun Cursor.getStringOrEmpty(index: Int): String =
        if (index < 0 || isNull(index)) "" else getString(index).orEmpty()

    private fun Cursor.getIntOr(index: Int, fallback: Int): Int =
        if (index < 0 || isNull(index)) fallback else getInt(index)

    private fun Cursor.getLongOr(index: Int, fallback: Long): Long =
        if (index < 0 || isNull(index)) fallback else getLong(index)
}

/**
 * Counts rows into albums during [GalleryStore.albums]'s single pass. Kept
 * apart from the cursor so the grouping rules are plain code a test can drive.
 * Rows arrive newest first, so the first row seen for an album is its cover.
 */
class AlbumTally(
    /** The cover's URI, made only for the rows that become covers rather than for every row. */
    private val coverUri: (Long, GalleryKind) -> Uri? = { _, _ -> null },
) {

    data class Row(
        val id: Long,
        val kind: GalleryKind,
        val bucketId: String,
        val bucketName: String,
        /** Folder and file name together, lower or upper case as stored. */
        val path: String,
        val favorite: Boolean,
        val sent: Boolean,
        /** When the file last changed, in epoch seconds; 0 when unknown. */
        val modifiedSec: Long = 0,
    )

    private class Count(var count: Int = 0, var coverId: Long = -1, var coverVideo: Boolean = false, var name: String = "") {
        var cover: Uri? = null
        var path: String = ""
        var modifiedSec: Long = 0
    }

    private val virtual = LinkedHashMap<AlbumKind, Count>()
    private val buckets = LinkedHashMap<String, Count>()

    fun add(row: Row) {
        // Disabled in custom slim build
    }

    /**
     * Recents always (an empty library still has a place to land), the other
     * collections when they hold something, in a fixed order, then the folders
     * biggest first. Videos is left out when they are not listed at all.
     */
    fun albums(videos: Boolean): List<GalleryAlbum> {
        return emptyList()
    }

    companion object {
        /** The same three spellings [com.wasimaster.wmkeyboard.core.reply.ReplyShots] looks for. */
        fun isScreenshot(path: String): Boolean {
        return false
    }

        fun isCamera(path: String): Boolean = "dcim/camera" in path.lowercase()
    }
}
