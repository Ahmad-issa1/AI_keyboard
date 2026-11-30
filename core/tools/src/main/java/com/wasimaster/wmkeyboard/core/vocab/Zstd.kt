package com.wasimaster.wmkeyboard.core.vocab

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * A Zstandard decompressor (RFC 8878), decode side only, in plain Kotlin.
 *
 * Two things need it. Anki 2.1.50 and later store the collection inside a
 * deck export as `collection.anki21b`, the SQLite file compressed with zstd.
 * And Kiwix's ZIM files compress their articles with it, a couple of
 * megabytes at a time ([com.wasimaster.wmkeyboard.core.tools.zim]). A native
 * library would cost a megabyte per ABI; this costs a few hundred lines.
 *
 * Supports everything a stock encoder writes: raw, RLE and compressed blocks,
 * Huffman and treeless literals, predefined / RLE / FSE / repeat sequence
 * tables, repeat offsets, several frames and skippable frames. Dictionaries
 * are refused (nothing read here uses one). The content checksum is skipped,
 * not verified: what comes out is checked by whatever opens it.
 *
 * Output streams through a buffer of at most the window (a few MB at the
 * default levels) rather than the whole file. The buffer grows as output
 * arrives, so a frame that names a huge window and holds little costs little.
 */
object Zstd {

    private const val MAGIC = 0xFD2FB528.toInt()
    private const val SKIPPABLE_MASK = 0xFFFFFFF0.toInt()
    private const val SKIPPABLE_MAGIC = 0x184D2A50
    private const val BLOCK_MAX = 128 * 1024

    /** The largest window accepted, unless the output limit is smaller; past it a frame is refused rather than OOMing the app. */
    const val MAX_WINDOW = 64 * 1024 * 1024

    /** What a frame's buffer starts at, before it has written that much. */
    private const val FIRST_BUFFER = 1024 * 1024

    /** Thrown once the output would pass the caller's limit. */
    class OutputLimitException : IOException("zstd output past the limit")

    /** Whether [head] starts with a zstd frame's magic number. */
    fun isZstd(head: ByteArray): Boolean =
        head.size >= 4 && readIntLe(head, 0) == MAGIC

    /**
     * Inflates every frame of [input] into [output]. Returns the number of
     * bytes written; throws [IOException] on corrupt data, and
     * [OutputLimitException] once more than [maxOutput] bytes would come out.
     */
    fun decompress(input: InputStream, output: OutputStream, maxOutput: Long = Long.MAX_VALUE): Long {
        return 0L
    }

    /**
     * Inflates the one frame [input] starts with and stops there, for a frame
     * with other data straight after it. Reads nothing past the frame.
     * Otherwise as [decompress].
     */
    fun decompressFrame(input: InputStream, output: OutputStream, maxOutput: Long = Long.MAX_VALUE): Long {
        return 0L
    }

    /** One frame after its magic number. A table or stream that points outside its block is corrupt data, not a crash. */
    private fun frame(source: Source, output: OutputStream, maxOutput: Long): Long = try {
        Frame(source, output, maxOutput).decode()
    } catch (e: IndexOutOfBoundsException) {
        throw IOException("Corrupt zstd data", e)
    }

    /** Convenience for small inputs and tests. */
    fun decompress(data: ByteArray, maxOutput: Long = Long.MAX_VALUE): ByteArray {
        return ByteArray(0)
    }

    // ---------------------------------------------------------------- input

    private class Source(private val input: InputStream) {
        fun byte(): Int {
        return 0
    }

        fun bytes(n: Int): ByteArray {
        return ByteArray(0)
    }

        fun intLeOrNull(): Int? {
        return null
    }

        fun intLe(): Int = intLeOrNull() ?: throw IOException("Truncated zstd data")

        fun skip(n: Long) {
        // Disabled in custom slim build
    }
    }

    // --------------------------------------------------------------- output

    /**
     * History buffer: keeps at least the window behind the write position and
     * lets the rest go. Each block reaches the output as the next one starts,
     * so an output that has all it wants can stop the frame there by throwing.
     */
    private class Window(windowSize: Int, private val out: OutputStream, private val maxOutput: Long) {
        private val keep = windowSize
        private val full = windowSize + 2 * BLOCK_MAX
        private var buf = ByteArray(minOf(full, FIRST_BUFFER))
        private var len = 0

        /** How much of [buf] the output has had. */
        private var written = 0

        /** The bytes that came before [buf]'s first. */
        private var dropped = 0L

        /** Makes room for one block's output: a bigger buffer while there is one to have, then the oldest bytes go. */
        fun reserve() {
        // Disabled in custom slim build
    }

        fun check(extra: Int) {
        // Disabled in custom slim build
    }

        fun put(b: Int) {
            buf[len++] = b.toByte()
        }

        fun put(src: ByteArray, off: Int, n: Int) {
        // Disabled in custom slim build
    }

        fun copyMatch(offset: Int, length: Int) {
        // Disabled in custom slim build
    }

        fun finish(): Long {
        return 0L
    }
    }

    // ------------------------------------------------------------ bitstreams

    /** Forward little-endian bit reader, for FSE table descriptions. */
    private class ForwardBits(private val data: ByteArray, private val start: Int, private val end: Int) {
        var bitPos = 0L

        fun read(n: Int): Int {
        return 0
    }

        fun peek(n: Int): Int {
        return 0
    }

        fun skip(n: Int) {
            bitPos += n
        }

        val bytesUsed: Int get() = ((bitPos + 7) ushr 3).toInt()
    }

    /**
     * Backward bit reader: the stream is read from its last byte towards its
     * first, most significant bit first, past a 1-bit end marker. Reads past
     * the start return zeros; [overflowed] says whether that happened.
     */
    private class BackwardBits(private val data: ByteArray, private val start: Int, end: Int) {
        var remaining: Int

        init {
            if (end <= start) throw IOException("Empty zstd bitstream")
            val last = data[end - 1].toInt() and 0xFF
            if (last == 0) throw IOException("Corrupt zstd bitstream")
            remaining = (end - start - 1) * 8 + (31 - Integer.numberOfLeadingZeros(last))
        }

        val overflowed: Boolean get() = remaining < 0

        fun peek(n: Int): Int {
        return 0
    }

        fun read(n: Int): Int {
        return 0
    }

        /** For offsets, which can be up to 31 bits. */
        fun readLong(n: Int): Long {
        return 0L
    }
    }

    // ------------------------------------------------------------------ FSE

    private class FseTable(val log: Int, val symbol: IntArray, val bits: IntArray, val base: IntArray) {
        companion object {
            /** A table that always yields [symbol] and reads nothing. */
            fun rle(symbol: Int) = FseTable(0, intArrayOf(symbol), intArrayOf(0), intArrayOf(0))

            fun build(norm: IntArray, symbols: Int, log: Int): FseTable {
                val size = 1 shl log
                val symbol = IntArray(size)
                val next = IntArray(symbols)
                var high = size - 1
                for (s in 0 until symbols) {
                    if (norm[s] == -1) {
                        symbol[high--] = s
                        next[s] = 1
                    } else {
                        next[s] = norm[s]
                    }
                }
                val step = (size ushr 1) + (size ushr 3) + 3
                val mask = size - 1
                var pos = 0
                for (s in 0 until symbols) {
                    repeat(maxOf(norm[s], 0)) {
                        symbol[pos] = s
                        do {
                            pos = (pos + step) and mask
                        } while (pos > high)
                    }
                }
                if (pos != 0) throw IOException("Corrupt zstd FSE table")
                val bits = IntArray(size)
                val base = IntArray(size)
                for (u in 0 until size) {
                    val s = symbol[u]
                    val state = next[s]++
                    val nb = log - (31 - Integer.numberOfLeadingZeros(state))
                    bits[u] = nb
                    base[u] = (state shl nb) - size
                }
                return FseTable(log, symbol, bits, base)
            }

            /** Reads a table description at [offset]; returns the table and the bytes it took. */
            fun read(data: ByteArray, offset: Int, end: Int, maxLog: Int, maxSymbol: Int): Pair<FseTable, Int> {
                val bits = ForwardBits(data, offset, end)
                val log = bits.read(4) + 5
                if (log > maxLog) throw IOException("zstd FSE accuracy too high")
                val norm = IntArray(maxSymbol + 1)
                var remaining = (1 shl log) + 1
                var threshold = 1 shl log
                var nbBits = log + 1
                var symbol = 0
                while (remaining > 1 && symbol <= maxSymbol) {
                    val max = (2 * threshold - 1) - remaining
                    val low = bits.peek(nbBits - 1)
                    var count: Int
                    if (low < max) {
                        count = low
                        bits.skip(nbBits - 1)
                    } else {
                        count = bits.peek(nbBits) and (2 * threshold - 1)
                        if (count >= threshold) count -= max
                        bits.skip(nbBits)
                    }
                    count--
                    remaining -= if (count < 0) -count else count
                    norm[symbol++] = count
                    if (count == 0) {
                        while (true) {
                            val repeat = bits.read(2)
                            repeat(repeat) { if (symbol <= maxSymbol) norm[symbol++] = 0 }
                            if (repeat != 3) break
                        }
                    }
                    while (remaining < threshold) {
                        nbBits--
                        threshold = threshold ushr 1
                    }
                }
                if (remaining != 1) throw IOException("Corrupt zstd FSE counts")
                return build(norm, symbol, log) to bits.bytesUsed
            }
        }
    }

    private class FseState(private val table: FseTable, stream: BackwardBits) {
        private var state = stream.read(table.log)
        val symbol: Int get() = table.symbol[state]

        fun update(stream: BackwardBits) {
        // Disabled in custom slim build
    }
    }

    // -------------------------------------------------------------- Huffman

    private class Huffman(val maxBits: Int, val symbol: IntArray, val length: IntArray) {
        fun decode(stream: BackwardBits): Int {
        return 0
    }

        companion object {
            private const val MAX_BITS = 11

            /** Reads a tree description at [offset]; returns the table and the bytes it took. */
            fun read(data: ByteArray, offset: Int, end: Int): Pair<Huffman, Int> {
                val header = data[offset].toInt() and 0xFF
                val weights = IntArray(256)
                var count: Int
                val used: Int
                if (header >= 128) {
                    count = header - 127
                    used = 1 + (count + 1) / 2
                    if (offset + used > end) throw IOException("Corrupt zstd Huffman header")
                    for (i in 0 until count) {
                        val b = data[offset + 1 + i / 2].toInt() and 0xFF
                        weights[i] = if (i % 2 == 0) b ushr 4 else b and 0xF
                    }
                } else {
                    used = 1 + header
                    if (offset + used > end) throw IOException("Corrupt zstd Huffman header")
                    val (table, tableBytes) = FseTable.read(data, offset + 1, offset + used, 6, 255)
                    val stream = BackwardBits(data, offset + 1 + tableBytes, offset + used)
                    val s1 = FseState(table, stream)
                    val s2 = FseState(table, stream)
                    count = 0
                    while (true) {
                        if (count > 254) throw IOException("Corrupt zstd Huffman weights")
                        weights[count++] = s1.symbol
                        s1.update(stream)
                        if (stream.overflowed) {
                            weights[count++] = s2.symbol
                            break
                        }
                        weights[count++] = s2.symbol
                        s2.update(stream)
                        if (stream.overflowed) {
                            weights[count++] = s1.symbol
                            break
                        }
                    }
                }
                var sum = 0
                for (i in 0 until count) {
                    if (weights[i] > MAX_BITS) throw IOException("Corrupt zstd Huffman weight")
                    if (weights[i] > 0) sum += 1 shl (weights[i] - 1)
                }
                if (sum == 0) throw IOException("Corrupt zstd Huffman weights")
                val maxBits = 32 - Integer.numberOfLeadingZeros(sum)
                val rest = (1 shl maxBits) - sum
                if (rest and (rest - 1) != 0) throw IOException("Corrupt zstd Huffman weights")
                weights[count++] = 32 - Integer.numberOfLeadingZeros(rest)
                if (maxBits > MAX_BITS) throw IOException("zstd Huffman tree too deep")

                val size = 1 shl maxBits
                val symbol = IntArray(size)
                val length = IntArray(size)
                var pos = 0
                for (w in 1..maxBits) {
                    for (s in 0 until count) {
                        if (weights[s] != w) continue
                        val span = 1 shl (w - 1)
                        val bits = maxBits + 1 - w
                        for (k in 0 until span) {
                            symbol[pos + k] = s
                            length[pos + k] = bits
                        }
                        pos += span
                    }
                }
                return Huffman(maxBits, symbol, length) to used
            }
        }
    }

    // ---------------------------------------------------------------- frame

    private val LL_BASE = intArrayOf(
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15,
        16, 18, 20, 22, 24, 28, 32, 40, 48, 64, 128, 256, 512, 1024, 2048, 4096,
        8192, 16384, 32768, 65536,
    )
    private val LL_BITS = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
        1, 1, 1, 1, 2, 2, 3, 3, 4, 6, 7, 8, 9, 10, 11, 12,
        13, 14, 15, 16,
    )
    private val ML_BASE = IntArray(53) { if (it < 32) it + 3 else 0 }.also {
        val tail = intArrayOf(35, 37, 39, 41, 43, 47, 51, 59, 67, 83, 99, 131, 259, 515, 1027, 2051, 4099, 8195, 16387, 32771, 65539)
        tail.copyInto(it, 32)
    }
    private val ML_BITS = IntArray(53).also {
        val tail = intArrayOf(1, 1, 1, 1, 2, 2, 3, 3, 4, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16)
        tail.copyInto(it, 32)
    }
    private val LL_DEFAULT = FseTable.build(
        intArrayOf(
            4, 3, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 1, 1,
            2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 2, 1, 1, 1, 1, 1,
            -1, -1, -1, -1,
        ),
        36,
        6,
    )
    private val ML_DEFAULT = FseTable.build(
        intArrayOf(
            1, 4, 3, 2, 2, 2, 2, 2, 2, 1, 1, 1, 1, 1, 1, 1,
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, -1,
            -1, -1, -1, -1, -1,
        ),
        53,
        6,
    )
    private val OF_DEFAULT = FseTable.build(
        intArrayOf(
            1, 1, 1, 1, 1, 1, 2, 2, 2, 1, 1, 1, 1, 1, 1, 1,
            1, 1, 1, 1, 1, 1, 1, 1, -1, -1, -1, -1, -1,
        ),
        29,
        5,
    )

    private class Frame(private val source: Source, private val output: OutputStream, private val maxOutput: Long) {
        private lateinit var window: Window
        private var huffman: Huffman? = null
        private var llTable: FseTable? = null
        private var ofTable: FseTable? = null
        private var mlTable: FseTable? = null
        private val rep = intArrayOf(1, 4, 8)
        private var literals = ByteArray(BLOCK_MAX)
        private var literalCount = 0

        fun decode(): Long {
        return 0L
    }

        /** Decodes the literals section into [literals]; returns where the sequences start. */
        private fun table(
            mode: Int,
            data: ByteArray,
            pos: Int,
            default: FseTable,
            previous: FseTable?,
            maxLog: Int,
            maxSymbol: Int,
        ): Pair<FseTable, Int> = when (mode) {
            0 -> default to 0
            1 -> {
                if (pos >= data.size) throw IOException("Corrupt zstd sequences")
                FseTable.rle(data[pos].toInt() and 0xFF) to 1
            }
            2 -> FseTable.read(data, pos, data.size, maxLog, maxSymbol)
            else -> (previous ?: throw IOException("zstd repeat table without a table")) to 0
        }
    }

    private fun readIntLe(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or
            ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)
}
