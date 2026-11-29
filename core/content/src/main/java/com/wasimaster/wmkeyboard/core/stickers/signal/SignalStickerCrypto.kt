package com.wasimaster.wmkeyboard.core.stickers.signal

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Opens what Signal's sticker CDN serves.
 *
 * A pack is public to anyone who holds its link, and the link is the key: the
 * manifest and every sticker are stored encrypted under keys derived from the
 * 32-byte `pack_key` the link carries, so the server never sees a picture.
 *
 * ```
 * blob      = IV(16) ‖ AES-256-CBC/PKCS5(plaintext) ‖ HMAC-SHA256(IV ‖ ciphertext)
 * key bytes = HKDF-SHA256(ikm = pack_key, salt = 32 zero bytes, info = "Sticker Pack", 64)
 *             first 32 = AES key, last 32 = MAC key
 * ```
 *
 * The same construction as Signal's `AttachmentCipherInputStream.createForStickerData`.
 * The MAC is checked before a single block is decrypted, and a blob that fails
 * it comes back as null rather than as an exception: from here a wrong key, a
 * truncated download and a tampered file are all the same answer.
 */
object SignalStickerCrypto {

    /** Hex characters in a `pack_id`: 16 bytes. */
    const val PACK_ID_LENGTH = 32

    /** Hex characters in a `pack_key`: 32 bytes. */
    const val PACK_KEY_LENGTH = 64

    private const val BLOCK = 16
    private const val KEY = 32
    private const val MAC = 32
    private const val HMAC = "HmacSHA256"
    private val INFO = "Sticker Pack".toByteArray(Charsets.US_ASCII)

    /** [value] lowercased when it is exactly [length] hex characters, else null. */
    fun hexOrNull(value: String, length: Int): String? {
        return null
    }

    fun packIdOrNull(value: String): String? = hexOrNull(value, PACK_ID_LENGTH)

    fun packKeyOrNull(value: String): String? = hexOrNull(value, PACK_KEY_LENGTH)

    /**
     * The plaintext of [blob], or null when [packKeyHex] is not a pack key or
     * the blob does not verify under it.
     */
    fun decrypt(blob: ByteArray, packKeyHex: String): ByteArray? {
        return null
    }

    /** RFC 5869 with SHA-256. An empty [salt] is the same as 32 zero bytes. */
    fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        return ByteArray(0)
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance(HMAC).run {
            init(SecretKeySpec(key, HMAC))
            doFinal(data)
        }

    private fun unhex(hex: String): ByteArray =
        ByteArray(hex.length / 2) { i ->
            ((Character.digit(hex[i * 2], HEX_RADIX) shl 4) or Character.digit(hex[i * 2 + 1], HEX_RADIX)).toByte()
        }

    private const val HEX_RADIX = 16
}
