package com.wasimaster.wmkeyboard.core.kdeconnect

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.SSLSocket

/**
 * Finds `_kdeconnect._udp` services. The engine has no mDNS of its own — on
 * Android that is `NsdManager`, which is not something a JVM module can name —
 * so the host supplies one, or none, in which case UDP announcements carry
 * discovery alone (which is how the protocol worked for its first decade).
 */
interface KdeMdns {
    /**
     * Announce ourselves and start browsing. The service instance name must be
     * [deviceId] and the TXT records `id`, `name`, `type`, `protocol` —
     * kdeconnect-kde ignores a record without `protocol`.
     */
    fun start(deviceId: String, name: String, type: String, protocolVersion: Int, tcpPort: Int, onFound: (Found) -> Unit)
    fun stop()

    data class Found(val deviceId: String, val address: InetAddress, val port: Int, val protocolVersion: Int)
}

/**
 * A KDE Connect device, complete: discovery, encrypted links, pairing, and the
 * plugins, behind one [state] to draw and one [events] stream to react to.
 *
 * ## Who gets a link
 *
 * - A **paired** device is dialled whenever it is heard, if [KdeEngineConfig.autoConnect].
 * - An **unpaired** device gets a link only while [setDiscovering] is on — the
 *   user is looking at the list of nearby devices, which is also the only time
 *   one could be paired. The reference clients link to every device on the LAN
 *   all the time; a keyboard has no business holding sockets open to strangers'
 *   laptops on a café network while its owner types a message.
 *
 * ## Threads
 *
 * Everything here may be called from any thread. Sockets live on
 * `Dispatchers.IO`; the per-device bookkeeping is guarded by one lock; state is
 * a `MutableStateFlow` updated atomically. [events] are delivered on whatever
 * thread produced them — collectors hop to their own.
 */
class KdeConnectEngine(
    /** Where the identity and the paired devices are kept; null keeps them in memory only. */
    private val dir: File?,
    private val ports: KdePorts = KdePorts(),
    private val mdns: KdeMdns? = null,
    private val fileSink: KdeFileSink? = null,
    fetchArt: ((String) -> ByteArray?)? = null,
    /** Loopback peers are ignored in production, as kdeconnect-kde does; tests are nothing but. */
    private val allowLoopback: Boolean = false,
    private val tlsProtocols: List<String> = KdeTls.DEFAULT_PROTOCOLS,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = {},
    /** Told about every connection and its bytes; the keyboard's network log. */
    private val traffic: KdeTrafficMeter? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private val _state = MutableStateFlow(KdeState())
    val state: StateFlow<KdeState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<KdeEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<KdeEvent> = _events.asSharedFlow()

    @Volatile private var config = KdeEngineConfig()
    @Volatile private var discovering = false
    @Volatile private var running = false

    /**
     * Pins every socket this engine dials or announces from to one network;
     * null (the default) leaves them on the system's default route. Read as
     * each socket is created, so it may be installed before [start] or
     * changed while running: the announce socket is made at [start], a dial
     * socket per connection. See [KdeSocketBinder].
     */
    @Volatile var socketBinder: KdeSocketBinder? = null

    private val trust = KdeTrustStore(dir)
    private var identity: KdeLocalIdentity? = null
    private var tls: KdeTls? = null
    private var transport: LanTransport? = null
    private var payloads: PayloadTransfer? = null
    private var announcer: Job? = null

    private class Record(var info: KdeDeviceInfo, paired: Boolean) {
        val pairing = KdePairing(paired) { info.protocolVersion }
        var link: KdeLink? = null
        var linkedAtMs: Long = 0
        var timer: Job? = null
    }

    private val records = HashMap<String, Record>()

    /** Paired devices the user asked for by hand while auto-connect is off. */
    private val wanted = HashSet<String>()

    private val host = Host()

    val mousepad = MousepadPlugin(host)
    val clipboard = ClipboardPlugin(host)
    val mpris = MprisRemotePlugin(host, fetchArt)
    val phoneMedia = MprisHostPlugin(host)
    val volume = SystemVolumePlugin(host)
    val commands = RunCommandPlugin(host)
    val presenter = PresenterPlugin(host)
    val share = SharePlugin(host)
    val ping = PingPlugin(host)
    val battery = BatteryPlugin(host)
    val findDevice = FindDevicePlugin(host)
    val lockDevice = LockPlugin(host)
    val codes = CodesPlugin(host)
    val sync = WmkSyncPlugin(host)

    private val plugins: List<KdePlugin> = listOf(
        mousepad, clipboard, mpris, phoneMedia, volume, commands, presenter, share, ping, battery, findDevice, lockDevice,
        codes, sync,
    )
    private val byIncoming: Map<String, List<KdePlugin>> =
        plugins.flatMap { p -> p.incoming.map { it to p } }.groupBy({ it.first }, { it.second })

    /** What the identity packet announces: the union of what the plugins handle. */
    val capabilities = KdeCapabilities(
        incoming = plugins.flatMapTo(sortedSetOf()) { it.incoming },
        outgoing = plugins.flatMapTo(sortedSetOf()) { it.outgoing },
    )

    val isRunning: Boolean get() = running

    /** True once something has been paired — the host's reason to run at all outside discovery. */
    fun hasPairedDevices(): Boolean = trust.all().isNotEmpty()

    fun configure(next: KdeEngineConfig) {
        // Disabled in custom slim build
    }

    /**
     * Brings the device onto the network. Idempotent. False when no TCP port
     * in the protocol's range could be bound.
     */
    @Synchronized
    fun start(): Boolean {
        return false
    }

    @Synchronized
    fun stop() {
        // Disabled in custom slim build
    }

    /** [stop], and the coroutines with it. The engine is unusable afterwards. */
    fun close() {
        stop()
        scope.cancel()
    }

    /**
     * The user is looking at the list of nearby devices (or not any more).
     * While on, unpaired devices are linked so they can be listed and paired,
     * and announcements go out every few seconds.
     */
    fun setDiscovering(on: Boolean) {
        // Disabled in custom slim build
    }

    /** Announce now: the keyboard just came up, the network changed, the user pressed Refresh. */
    fun announce() {
        // Disabled in custom slim build
    }

    /** [announce], when the last thing heard from a paired device is old enough to doubt the link. */
    fun probe(staleAfterMs: Long = STALE_LINK_MS) {
        // Disabled in custom slim build
    }

    /** Announce to one host directly — "add a device by address". */
    fun announceTo(host: String, port: Int = ports.udpTarget) {
        // Disabled in custom slim build
    }

    /** Where our announcements are heard and where we accept connections. For tests and diagnostics. */
    val udpPort: Int get() = transport?.udpPort ?: 0
    val tcpPort: Int get() = transport?.tcpPort ?: 0

    // ---- pairing ----

    /** The computer whose pairing code was scanned, until its link comes up. */
    @Volatile private var pendingCode: KdePairCode? = null

    /**
     * Pairs with the computer a scanned code names: dials it straight at the
     * address in the code (no discovery needed), and once the link is up and
     * its certificate is the one the code vouches for, asks to pair carrying
     * the code's token, which the computer accepts without asking. Turns
     * discovery on, as any pairing needs; the caller turns it off again.
     */
    fun pairByCode(code: KdePairCode): Boolean {
        return false
    }

    /** The token a pairing code of ours carries, and when it stops being good. */
    private class PairToken(val value: String, val expiresAtMs: Long)

    @Volatile private var pairToken: PairToken? = null

    /**
     * Mints the one-time token for a pairing code this device shows (a QR
     * code the other phone scans). A pair request that brings it back within
     * [ttlMs] is accepted without a prompt: whoever scanned the code was
     * standing at this screen, which is the question the prompt asks. One
     * token is live at a time; issuing another retires the last. A request
     * with a wrong or stale token is treated as any other and prompts.
     */
    fun issuePairToken(ttlMs: Long = DEFAULT_PAIR_TOKEN_TTL_MS): String {
        return ""
    }

    /** True exactly once per issued token: the token is spent whether or not pairing then completes. */
    private fun consumePairToken(presented: String): Boolean = synchronized(lock) {
        val live = pairToken
        when {
            live == null -> false
            now() > live.expiresAtMs -> {
                pairToken = null
                false
            }
            MessageDigest.isEqual(live.value.toByteArray(Charsets.UTF_8), presented.toByteArray(Charsets.UTF_8)) -> {
                pairToken = null
                true
            }
            else -> false
        }
    }

    fun requestPair(deviceId: String) {
        // Disabled in custom slim build
    }

    fun acceptPair(deviceId: String) = withRecord(deviceId) { r -> apply(deviceId, r) { it.accept() } }

    /** Reject their request, or withdraw ours. */
    fun cancelPair(deviceId: String) = withRecord(deviceId) { r -> apply(deviceId, r) { it.cancel() } }

    fun unpair(deviceId: String) {
        // Disabled in custom slim build
    }

    /** Dial a paired device by hand. Only meaningful with auto-connect off. */
    fun connect(deviceId: String) {
        // Disabled in custom slim build
    }

    fun setPluginEnabled(deviceId: String, pluginKey: String, enabled: Boolean) {
        // Disabled in custom slim build
    }

    @Volatile private var keyboardShown = false

    /** The keyboard is on screen over a field, or it is not: what PC typing is gated on. */
    fun setKeyboardShown(shown: Boolean) {
        // Disabled in custom slim build
    }

    // ---- links ----

    private fun selfInfo(): KdeDeviceInfo = KdeDeviceInfo(
        id = identity?.deviceId.orEmpty(),
        name = config.deviceName,
        type = config.deviceType,
        protocolVersion = KDE_PROTOCOL_VERSION,
        incoming = capabilities.incoming,
        outgoing = capabilities.outgoing,
    )

    // ---- pairing effects ----

    private inline fun apply(deviceId: String, record: Record, step: (KdePairing) -> List<KdePairing.Effect>) {
        val effects = synchronized(record.pairing) { step(record.pairing) }
        runEffects(deviceId, record, effects)
    }

    private fun runEffects(deviceId: String, record: Record, effects: List<KdePairing.Effect>) {
        // Disabled in custom slim build
    }

    // ---- bookkeeping ----

    /** Must be called with [lock] held. */
    private fun recordFor(id: String, info: KdeDeviceInfo, paired: Boolean): Record =
        records.getOrPut(id) { Record(info, paired) }

    private inline fun withRecord(deviceId: String, block: (Record) -> Unit) {
        val record = synchronized(lock) { records[deviceId] } ?: return
        block(record)
    }

    private fun update(deviceId: String, change: (KdeDevice) -> KdeDevice) {
        // Disabled in custom slim build
    }

    private fun KdeTrustedDevice.toInfo() =
        KdeDeviceInfo(id, name, KdeDeviceType.fromWire(type), protocolVersion)

    private fun KdeTrustedDevice.toDevice() = KdeDevice(
        id = id,
        name = name,
        type = KdeDeviceType.fromWire(type),
        paired = true,
        pairState = KdePairState.PAIRED,
        address = lastAddress,
        fingerprint = x509()?.let(DerCertificate::fingerprint).orEmpty(),
        disabled = disabled,
    )

    private fun List<KdeDevice>.sortedForDisplay(): List<KdeDevice> =
        sortedWith(compareByDescending<KdeDevice> { it.paired }.thenByDescending { it.reachable }.thenBy { it.name.lowercase() })

    private inner class Host : KdePluginHost {
        override val config: KdeEngineConfig get() = this@KdeConnectEngine.config
        override val fileSink: KdeFileSink? get() = this@KdeConnectEngine.fileSink
        override fun now(): Long = this@KdeConnectEngine.now()

        override fun send(deviceId: String, packet: KdePacket): Boolean {
        return false
    }

        override fun device(deviceId: String): KdeDevice? = _state.value.device(deviceId)
        override fun update(deviceId: String, change: (KdeDevice) -> KdeDevice) = this@KdeConnectEngine.update(deviceId, change)
        override fun emit(event: KdeEvent) {
            _events.tryEmit(event)
        }

        override fun connectedIds(): List<String> = synchronized(lock) {
            records.filter { (_, r) -> r.pairing.state == KdePairState.PAIRED && r.link?.isOpen == true }.keys.toList()
        }

        override fun upload(
            deviceId: String,
            header: KdePacket,
            size: Long,
            source: InputStream,
            cancelled: () -> Boolean,
            onProgress: (Long) -> Unit,
        ): Boolean {
        return false
    }

        override fun download(
            deviceId: String,
            packet: KdePacket,
            sink: OutputStream,
            cancelled: () -> Boolean,
            onProgress: (Long) -> Unit,
        ): Boolean {
        return false
    }

        override fun launch(block: suspend () -> Unit) {
            scope.launch { block() }
        }
    }

    private companion object {
        const val MAX_UNPAIRED_LINKS = 42
        const val DEFAULT_PAIR_TOKEN_TTL_MS = 10 * 60_000L
        const val PAIR_TOKEN_BYTES = 24
        const val DUPLICATE_WINDOW_MS = 3_000L
        const val STALE_LINK_MS = 45_000L
        val ANNOUNCE_RAMP_MS = longArrayOf(1_500L, 3_500L, 5_000L)
    }
}
