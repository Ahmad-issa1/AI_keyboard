package com.wasimaster.wmkeyboard.core.kdeconnect

import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * `kdeconnect.share.request`, both ways: text, a link, or files.
 *
 * A file is a header packet announcing a payload; the bytes travel on a second
 * connection ([PayloadTransfer]). Several files are one *composite* transfer:
 * each header carries the running `numberOfFiles` / `totalPayloadSize`, and a
 * `share.request.update` packet ahead of them says the same, so the desktop can
 * draw one progress bar instead of several. Those totals are decoration — a
 * receiver must never wait on them, and this one does not.
 */
class SharePlugin internal constructor(host: KdePluginHost) : KdePlugin(host) {
    override val incoming = setOf(KdeTypes.SHARE_REQUEST, KdeTypes.SHARE_REQUEST_UPDATE)
    override val outgoing = setOf(KdeTypes.SHARE_REQUEST, KdeTypes.SHARE_REQUEST_UPDATE)
    override val key = KdePluginKeys.SHARE

    private val ids = AtomicLong(1)
    private val cancelled = ConcurrentHashMap.newKeySet<Long>()

    fun sendText(deviceId: String, text: String): Boolean {
        return false
    }

    /** The desktop opens [url] with whatever handles its scheme. */
    fun sendUrl(deviceId: String, url: String): Boolean {
        return false
    }

    /**
     * Queues [files] as one composite transfer and returns at once; progress
     * shows up in [KdeDevice.transfers]. [open] asks the desktop to open each
     * file when it lands.
     */
    fun sendFiles(deviceId: String, files: List<KdeOutgoingFile>, open: Boolean = false) {
        // Disabled in custom slim build
    }

    fun cancel(transferId: Long) {
        cancelled += transferId
    }

    fun clearFinished(deviceId: String) {
        // Disabled in custom slim build
    }

    override fun onPacket(deviceId: String, packet: KdePacket) {
        if (packet.type == KdeTypes.SHARE_REQUEST_UPDATE || !enabledFor(deviceId)) return
        val name = host.device(deviceId)?.name.orEmpty()
        when {
            packet.hasPayload || packet.has("filename") -> receiveFile(deviceId, name, packet)
            packet.has("text") -> packet.string("text")?.takeIf { it.isNotEmpty() }
                ?.let { host.emit(KdeEvent.TextReceived(deviceId, name, it)) }
            packet.has("url") -> packet.string("url")?.takeIf { it.isNotBlank() }
                ?.let { host.emit(KdeEvent.UrlReceived(deviceId, name, it)) }
        }
    }

    private fun receiveFile(deviceId: String, deviceName: String, packet: KdePacket) {
        // Disabled in custom slim build
    }

    internal companion object {
        const val MAX_TRANSFERS = 20
        const val PROGRESS_STEP = 256L * 1024

        /**
         * A name that is only a name. The peer chooses it, so path separators,
         * parent references and control characters all go before it reaches a
         * file system; a name with nothing left gets a timestamp, as the
         * desktop does for a share that arrives without one.
         */
        fun safeFileName(raw: String?, nowMs: Long): String {
        return ""
    }
    }
}
