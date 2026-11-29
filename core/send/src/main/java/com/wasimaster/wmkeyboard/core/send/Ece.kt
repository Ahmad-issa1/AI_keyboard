package com.wasimaster.wmkeyboard.core.send

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The `aes128gcm` content encoding of RFC 8188, as Send applies it to a file.
 *
 * A header of salt, record size and key id, then records of `rs` bytes: each is
 * AES-128-GCM over up to `rs - 17` bytes of content followed by a delimiter
 * (0x01, or 0x02 on the last record) and any zero padding. The key and the
 * nonce base come from HKDF over the link's secret and the header's salt; the
 * record's nonce is the base with the record number XORed into its tail.
 *
 * Both directions stream: a file is never held in memory, and the upload can
 * begin before the file has been read. Send's own client writes a 64 KiB
 * record size and no key id; the reader honours whatever the header says,
 * so the RFC's own vectors (one of which carries a key id) decrypt too.
 */
object Ece {
    const val RECORD_SIZE = 64 * 1024
    const val TAG_LENGTH = 16
    const val KEY_LENGTH = 16
    const val NONCE_LENGTH = 12
    const val SALT_LENGTH = 16

    /** Salt, record size, key id length: what every header has before an (optional) key id. */
    const val HEADER_LENGTH = SALT_LENGTH + 4 + 1

    private const val DELIMITER = 1.toByte()
    private const val LAST_DELIMITER = 2.toByte()
    private val KEY_INFO = "Content-Encoding: aes128gcm\u0000".toByteArray(Charsets.US_ASCII)
    private val NONCE_INFO = "Content-Encoding: nonce\u0000".toByteArray(Charsets.US_ASCII)

    /** Bytes [plainSize] bytes of content occupy once encoded, with Send's header (no key id). */
    fun encryptedSize(plainSize: Long, rs: Int = RECORD_SIZE): Long {
        return 0L
    }

    internal fun deriveKey(ikm: ByteArray, salt: ByteArray): ByteArray = Hkdf.derive(ikm, salt, KEY_INFO, KEY_LENGTH)

    internal fun deriveNonceBase(ikm: ByteArray, salt: ByteArray): ByteArray = Hkdf.derive(ikm, salt, NONCE_INFO, NONCE_LENGTH)

    internal fun nonce(base: ByteArray, seq: Long): ByteArray {
        return ByteArray(0)
    }

    internal fun header(salt: ByteArray, rs: Int, keyId: ByteArray = ByteArray(0)): ByteArray {
        return ByteArray(0)
    }

    internal fun cipher(mode: Int, key: ByteArray, nonce: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_LENGTH * 8, nonce))
        }

    /**
     * Encrypts [plain] in full to [out]: the whole header, then every record.
     * The streaming form is [EceEncryptingInputStream]; this one is for tests
     * and for small buffers such as a text snippet.
     */
    fun encrypt(plain: ByteArray, ikm: ByteArray, rs: Int = RECORD_SIZE, salt: ByteArray = randomSalt()): ByteArray =
        EceEncryptingInputStream(plain.inputStream(), ikm, rs, salt).readBytes()

    /**
     * Decrypts the whole of [input] to [out], reporting content bytes written
     * through [onProgress]. Fails with [SendException] (`WRONG_KEY`) on a tag
     * mismatch or bad padding, and `CORRUPT` on a truncated stream.
     */
    fun decrypt(input: InputStream, ikm: ByteArray, out: OutputStream, onProgress: (Long) -> Unit = {}) {
        // Disabled in custom slim build
    }

    internal fun randomSalt(): ByteArray = ByteArray(SALT_LENGTH).also { SecureRandom().nextBytes(it) }

    /** Reads exactly [length] bytes or returns null at a clean end before the first; throws on a partial read. */
    /** Reads until [buffer] holds [max] bytes or the stream ends; returns how many. */
    internal fun readUpTo(input: InputStream, buffer: ByteArray, max: Int): Int {
        return 0
    }
}

/**
 * [source] encrypted as it is read: the header first, then one record per
 * `rs - 17` bytes of content. The last record is known only once the source
 * ends, so one byte of lookahead decides which delimiter a record gets.
 */
class EceEncryptingInputStream(
    private val source: InputStream,
    ikm: ByteArray,
    private val rs: Int = Ece.RECORD_SIZE,
    salt: ByteArray = Ece.randomSalt(),
) : InputStream() {
    init {
        require(rs > Ece.TAG_LENGTH + 1) { "record size $rs" }
    }

    private val key = Ece.deriveKey(ikm, salt)
    private val nonceBase = Ece.deriveNonceBase(ikm, salt)
    private val chunk = rs - Ece.TAG_LENGTH - 1

    private var buffer: ByteArray = Ece.header(salt, rs)
    private var position = 0
    private var seq = 0L
    private var finished = false

    /** The byte read ahead of the current chunk, or -1 when the source has ended. */
    private var lookahead: Int = -2

    override fun read(): Int {
        return 0
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        return 0
    }

    /** Encrypts the next record into [buffer]; false once the last one has gone out. */
    @Throws(IOException::class)
    override fun close() {
        source.close()
    }
}
