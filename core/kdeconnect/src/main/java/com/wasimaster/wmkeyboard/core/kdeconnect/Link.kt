package com.wasimaster.wmkeyboard.core.kdeconnect

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocket

/**
 * An established, encrypted connection to one device: newline-delimited JSON
 * both ways until somebody closes it.
 *
 * One coroutine reads and one writes. All writes funnel through one outbox so two
 * callers can never interleave half a packet each, and the writer looks at
 * what is queued: a finger dragging across the touchpad makes a packet per
 * frame, and when the socket falls behind, consecutive pure-movement packets
 * are **added together** rather than sent one by one. The pointer lands in the
 * same place, and the backlog that would otherwise play out as a slow-motion
 * replay of the drag never forms.
 */
internal class KdeLink(
    val info: KdeDeviceInfo,
    val certificate: X509Certificate,
    private val socket: SSLSocket,
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val onPacket: (KdeLink, KdePacket) -> Unit,
    private val onClosed: (KdeLink) -> Unit,
    traffic: KdeTrafficMeter? = null,
) {
    val address: InetAddress = socket.inetAddress

    private val tap: KdeTrafficTap? = traffic?.open(KdeTrafficKind.LINK, socket.inetAddress, socket.port)

    @Volatile var lastReceivedMs: Long = now()
        private set

    private val closed = AtomicBoolean(false)
    private val outbox = Channel<KdePacket>(Channel.UNLIMITED)

    val isOpen: Boolean get() = !closed.get()

    /**
     * Starts reading and writing. Separate from construction so the engine can
     * file the link under its device id first: the peer's opening packets
     * arrive within milliseconds, and their handlers look the link up.
     */
    fun start() {
        // Disabled in custom slim build
    }

    /** Queues [packet]; false when the link is already closed. Never blocks. */
    fun send(packet: KdePacket): Boolean = !closed.get() && outbox.trySend(packet).isSuccess

    fun close() {
        // Disabled in custom slim build
    }

    /**
     * Closes once everything already queued has been written. [close] hangs up
     * at once and drops the outbox, so a packet sent just before it, such as
     * the unpair that precedes dropping a device, only went out if the writer
     * happened to be awake already; otherwise the peer stayed paired. Ending
     * the outbox lets [writeLoop] drain it and close on its way out. The
     * timer covers a writer stuck on a peer that stopped reading.
     */
    fun closeAfterSending() {
        // Disabled in custom slim build
    }

    companion object {
        /** Both reference clients cap a packet at 32 MiB. */
        const val MAX_PACKET_BYTES = 32 * 1024 * 1024

        /** How long [closeAfterSending] gives the outbox before hanging up anyway. */
        const val FLUSH_TIMEOUT_MS = 2_000L
    }
}

/**
 * The second connection a payload travels on.
 *
 * The sender listens on a port in 1739–1764 and names it in the announcing
 * packet's `payloadTransferInfo`; the receiver dials it. TLS here is the
 * ordinary way round — **the listener is the TLS server** — unlike the control
 * link. Both ends pin the certificate of the link the transfer belongs to, so
 * a payload socket can only ever be the paired device.
 *
 * The receiver dials the *link's* address, never one named in the packet: a
 * packet is data from the peer, and an address in it would be the peer telling
 * us where to connect.
 */
internal class PayloadTransfer(
    private val tls: KdeTls,
    private val ports: KdePorts,
    private val traffic: KdeTrafficMeter? = null,
    private val binder: () -> KdeSocketBinder? = { null },
) {
    /** A listening socket for one upload. Closed by [serve] or by the caller on failure. */
    fun listen(): ServerSocket? {
        return null
    }

    /**
     * Waits for the peer to fetch, then streams [source] to it. Returns the
     * bytes sent.
     *
     * @throws IOException on timeout, a wrong certificate, or a broken pipe
     */
    fun serve(
        server: ServerSocket,
        peer: X509Certificate,
        source: InputStream,
        cancelled: () -> Boolean,
        onProgress: (Long) -> Unit,
    ): Long {
        return 0L
    }

    /**
     * Fetches a payload of [size] bytes (-1: until the peer closes) from
     * [address]:[port] into [sink]. Returns the bytes received.
     *
     * @throws IOException when the transfer stops short of [size]
     */
    fun fetch(
        address: InetAddress,
        port: Int,
        peer: X509Certificate,
        size: Long,
        sink: OutputStream,
        cancelled: () -> Boolean,
        onProgress: (Long) -> Unit,
    ): Long {
        return 0L
    }

    companion object {
        const val CHUNK = 4096

        /** kdeconnect-kde waits 30 s for the other end to fetch; kdeconnect-android 10. */
        const val ACCEPT_TIMEOUT_MS = 30_000
        const val IO_TIMEOUT_MS = 30_000
    }
}
