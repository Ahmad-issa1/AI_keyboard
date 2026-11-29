package com.wasimaster.wmkeyboard.core.stickers.signal

/** One sticker as a Signal pack lists it. [id] is also its file name on the CDN. */
data class SignalSticker(
    val id: Int,
    val emoji: String = "",
    /** Newer packs say `image/webp`, `image/png` or `image/apng`; older ones say nothing. */
    val contentType: String = "",
)

/**
 * A Signal pack's decrypted `manifest.proto`.
 *
 * ```
 * message Pack {
 *   message Sticker { uint32 id = 1; string emoji = 2; string contentType = 3; }
 *   string title = 1; string author = 2; Sticker cover = 3; repeated Sticker stickers = 4;
 * }
 * ```
 *
 * Read by hand: it is two messages and four field types, and the app carries no
 * protobuf runtime to read them with.
 */
data class SignalPackManifest(
    val title: String,
    val author: String,
    /** The sticker shown for the pack. Falls back to the first one listed. */
    val coverId: Int,
    val stickers: List<SignalSticker>,
) {
    companion object {

        private const val TITLE = 1
        private const val AUTHOR = 2
        private const val COVER = 3
        private const val STICKERS = 4

        private const val STICKER_ID = 1
        private const val STICKER_EMOJI = 2
        private const val STICKER_CONTENT_TYPE = 3

        /** The manifest in [bytes], or null when they are not one. */
        fun parse(bytes: ByteArray): SignalPackManifest? {
        return null
    }

    }
}

/**
 * One protobuf field: its number, and either a [value] (varint and the two
 * fixed widths) or the range of a length-delimited payload.
 */
internal class ProtoField(
    val number: Int,
    val value: Long,
    val from: Int,
    val until: Int,
    val isBytes: Boolean,
) {
    fun text(data: ByteArray): String = if (isBytes) data.decodeToString(from, until) else ""
}

/**
 * Just enough protobuf to walk a message: every wire type is read or skipped,
 * so a field added to the format later does not break the ones read here.
 * Anything malformed ends the walk with null.
 */
internal class ProtoReader(
    private val data: ByteArray,
    private var offset: Int = 0,
    private val end: Int = data.size,
) {
    val exhausted: Boolean get() = offset >= end

    fun next(): ProtoField? {
        return null
    }

    private companion object {
        const val WIRE_BITS = 7L
        const val FIELD_SHIFT = 3
        const val WIRE_VARINT = 0
        const val WIRE_FIXED64 = 1
        const val WIRE_LENGTH_DELIMITED = 2
        const val WIRE_FIXED32 = 5
        const val FIXED64_BYTES = 8
        const val FIXED32_BYTES = 4
        const val BYTE_MASK = 0xFFL
        const val PAYLOAD_MASK = 0x7FL
        const val CONTINUATION_MASK = 0x80L
        const val VARINT_BITS = 7
        const val MAX_SHIFT = 63
    }
}
