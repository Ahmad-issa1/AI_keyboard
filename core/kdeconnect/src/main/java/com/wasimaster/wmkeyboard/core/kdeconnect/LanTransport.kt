package com.wasimaster.wmkeyboard.core.kdeconnect

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLSocket

/**
 * The ports the protocol fixes. Tests pass zeros to get ephemeral ones, so two
 * engines can share a machine — and a CI box that happens to run KDE Connect.
 */
data class KdePorts(
    /** Where identity announcements are listened for. */
    val udp: Int = 1716,
    /** Where announcements are *sent*: always 1716, whatever the peer's TCP port is. */
    val udpTarget: Int = 1716,
    val tcpMin: Int = 1716,
    val tcpMax: Int = 1764,
    val payloadMin: Int = 1739,
    val payloadMax: Int = 1764,
) {
    /** False under test, where a peer's TCP port is whatever the OS handed out. */
    val strict: Boolean get() = tcpMin != 0

    companion object {
        val Ephemeral = KdePorts(udp = 0, udpTarget = 0, tcpMin = 0, tcpMax = 0, payloadMin = 0, payloadMax = 0)
    }
}

/**
 * Finding devices on the LAN and turning them into encrypted links.
 *
 * ## How two devices meet
 *
 * One of them broadcasts its identity packet over UDP to port 1716, with the
 * TCP port it listens on. Whoever hears it **dials that TCP port** and opens
 * with its own identity as one plaintext line. Then TLS starts — with the roles
 * the wrong way round: **the side that dialled is the TLS server**, the side
 * that accepted the connection is the TLS client. (Payload sockets, see
 * [PayloadTransfer], are the normal way round. Both halves are the protocol;
 * neither is a choice made here.)
 *
 * Under protocol 8 both sides then send their identity *again*, encrypted, and
 * that second copy is the one that counts: the plaintext line and the UDP
 * datagram are hints about whom to connect to, nothing more.
 *
 * A link is handed to [onLink] only after all of that, together with the
 * certificate the peer presented. Whether that certificate is *trusted* was
 * already enforced by [KdeTls]: for a paired id the handshake fails unless it
 * is the stored one.
 */
internal class LanTransport(
    private val scope: CoroutineScope,
    private val self: () -> KdeDeviceInfo,
    private val tls: KdeTls,
    private val trust: KdeTrustStore,
    private val ports: KdePorts,
    private val allowLoopback: Boolean,
    private val now: () -> Long,
    private val log: (String) -> Unit,
    /** Read per socket, so a binder installed after [start] still applies to later dials. */
    private val binder: () -> KdeSocketBinder?,
    /**
     * Whether a fresh connection to this device id is wanted. False while a
     * healthy link to it exists: a desktop re-announces on every network
     * change, and answering each one would rebuild a working link for nothing.
     */
    private val wantsDial: (String) -> Boolean,
    private val onLink: (KdeDeviceInfo, X509Certificate, SSLSocket) -> Unit,
) {
    private var udp: DatagramSocket? = null
    private var server: ServerSocket? = null
    private var jobs: List<Job> = emptyList()

    /** Last dial per device id and per address, for the one-second rule both reference clients keep. */
    private val lastDial = ConcurrentHashMap<String, Long>()

    @Volatile var tcpPort: Int = 0
        private set

    @Volatile var udpPort: Int = 0
        private set

    /** Whether announcements from others can be heard. Sending works either way. */
    @Volatile var listening: Boolean = false
        private set

    @Synchronized
    fun start(): Boolean {
        return false
    }

    @Synchronized
    fun stop() {
        // Disabled in custom slim build
    }

    /**
     * Says "I am here" to the broadcast address of every interface that has
     * one — the default route alone would miss a hotspot the phone itself is
     * serving — and to each of [hosts] directly. That last part is the whole of
     * "add a device by address": a unicast announcement, which the device then
     * answers by dialling us. It is not a TCP connection from our side.
     */
    fun announce(hosts: Collection<String>) {
        // Disabled in custom slim build
    }

    /** One announcement to one socket address. What tests use in place of a broadcast. */
    fun announceTo(address: InetSocketAddress) {
        // Disabled in custom slim build
    }

    /**
     * Dials a device found some other way than its UDP announcement (mDNS).
     * The id has to be known beforehand: kdeconnect-kde refuses a connection
     * whose opening line does not name it.
     */
    fun dial(address: InetAddress, port: Int, deviceId: String, protocolVersion: Int) {
        // Disabled in custom slim build
    }

    /** One identity datagram: dial its sender back, if it is someone we want a link to. */
    /**
     * After TLS: the encrypted identity exchange (protocol 8), then the checks
     * that tie the three things a peer has told us together — the id it was
     * contacted under, the id in its identity, and the name on its certificate.
     */
    private fun broadcastAddresses(): List<InetAddress> = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
            .flatMap { it.interfaceAddresses.asSequence() }
            .mapNotNull { it.broadcast }
            .toList()
    }.getOrDefault(emptyList())

    companion object {
        /** kdeconnect-kde caps identity packets at 8 KiB; kdeconnect-android at 512 KiB. Read generously. */
        const val MAX_IDENTITY_BYTES = 64 * 1024
        const val CONNECT_TIMEOUT_MS = 10_000
        const val HANDSHAKE_TIMEOUT_MS = 10_000
        const val MIN_DIAL_INTERVAL_MS = 1_000L
        private const val MAX_RATE_ENTRIES = 255
        private val HOST = Regex("^[0-9A-Za-z.:%_-]+$")

        /**
         * kdeconnect-kde rewrites anything outside `[A-Za-z0-9_]` to `_` before
         * comparing an id with a certificate's name (ids become D-Bus paths
         * there), so an old hyphenated id and its certificate still match.
         */
        fun normalizeId(id: String): String = id.replace(Regex("[^A-Za-z0-9_]"), "_")
    }
}

/** Why something failed, for a log line: the message, or the exception's name when it has none. */
internal fun Throwable.brief(): String = message ?: javaClass.simpleName

/**
 * One line from [input], without its `\n`, read a byte at a time so nothing
 * past the newline is consumed. Null at end of stream before any byte, or when
 * the line passes [max] bytes — an oversized identity is an attack or a bug,
 * and either way not something to buffer.
 */
internal fun readLineBounded(input: InputStream, max: Int): String? {
        return null
    }
