package com.wasimaster.wmkeyboard.core.send

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** A browser (or app) a PairDrop server says is on this network. */
data class PairDropPeer(val id: String, val name: String, val rtc: Boolean, val model: String = "")

/**
 * The data channel to one PairDrop peer. WebRTC is the normal way and needs a native
 * library this module cannot hold, so it arrives through this interface;
 * [PairDropClient] uses the server's relay when there is none and the server allows it.
 */
interface PairDropRtc {

    /** Opens a connection to [peerId]. A [caller] makes the offer, and the channel. */
    fun connect(peerId: String, caller: Boolean, iceServers: JsonElement?, events: Events): Connection

    interface Connection {
        /** An `sdp` or `ice` object the other side sent through the server. */
        fun onSignal(signal: JsonObject)
        fun sendText(text: String)
        fun sendBytes(bytes: ByteArray, length: Int)
        fun close()
    }

    interface Events {
        /** An `sdp` or `ice` object for the other side. */
        fun onSignal(signal: JsonObject)
        fun onOpen()
        fun onText(text: String)
        fun onBytes(bytes: ByteArray)
        fun onClosed()
    }
}

/**
 * PairDrop's protocol, so the phone can trade files with any browser that has a
 * PairDrop page open on the same network. Written from what the protocol sends;
 * PairDrop's own code is GPL-3.0 and none of it is in this MIT project.
 *
 * A WebSocket to the server (`/server`) says who else shares this public address and
 * passes signalling between them. The files then go peer to peer: a `request` listing
 * them, `files-transfer-response`, and for each a `header`, its bytes in chunks of
 * 64,000, a `partition` every million bytes which the receiver answers before more
 * comes, and `file-transfer-complete`. Nothing is written without [Listener.onOffer]
 * being answered yes.
 *
 * Paired devices and public rooms are not here: only the room of devices on one
 * network. Off unless switched on, since a server the user may not run sees this
 * phone's address and name.
 */
class PairDropClient(
    private val baseUrl: String,
    private val http: OkHttpClient,
    private val sink: SendSink,
    private val rtc: PairDropRtc?,
    private val displayName: String,
    private val listener: Listener,
) {

    interface Listener {
        fun onPeers(peers: List<PairDropPeer>)
        fun onTransfer(transfer: LanTransfer)
        fun onOffer(offer: PeerOffer)

        /** Whether the server is reachable, and whether it can carry files with no WebRTC here. */
        fun onConnection(connected: Boolean, relay: Boolean) = Unit
    }

    /** One peer: its link, the files it is promised or sending, and who it says it is. */
    private inner class Session(val peerId: String, var roomType: String, var roomId: String?) {
        @Volatile var connection: PairDropRtc.Connection? = null

        @Volatile var open = false

        @Volatile var name: String = ""

        @Volatile var answer: CountDownLatch? = null

        @Volatile var accepted = false

        @Volatile var partition: CountDownLatch? = null

        @Volatile var fileDone: CountDownLatch? = null

        var promised = ArrayDeque<SendFileEntry>()
        var requestPending = false
        var incoming: Incoming? = null

        fun sendText(body: JsonObject) {
        // Disabled in custom slim build
    }

        fun sendBytes(bytes: ByteArray, length: Int) {
        // Disabled in custom slim build
    }

        fun close() {
        // Disabled in custom slim build
    }
    }

    private inner class Incoming(val session: Session, val entry: SendFileEntry) {
        val id = nextId.getAndIncrement()
        val target = sink.create(LanShare.safeName(entry.name), entry.size, entry.type.ifBlank { OCTET_STREAM })
        var done = 0L
        var lastReport = 0L
        var lastProgress = 0.0

        fun report(state: LanTransfer.State, location: String? = null) = listener.onTransfer(
            LanTransfer(id, entry.name, entry.size, entry.type, done, incoming = true, state = state, peer = session.name.ifBlank { session.peerId }, location = location),
        )

        fun fail() {
        // Disabled in custom slim build
    }
    }

    private val peers = ConcurrentHashMap<String, PairDropPeer>()
    private val sessions = ConcurrentHashMap<String, Session>()
    private val nextId = AtomicLong(1)

    /** Bytes and messages of a peer land in the order they came, off the socket's own thread. */
    private val inbox: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, "pairdrop").apply { isDaemon = true } }

    @Volatile private var socket: WebSocket? = null

    @Volatile private var iceServers: JsonElement? = null

    @Volatile private var relay = false

    @Volatile private var stopped = false

    /** Connects; the server's list of peers arrives through [Listener.onPeers]. */
    fun start() {
        // Disabled in custom slim build
    }

    fun stop() {
        // Disabled in custom slim build
    }

    private fun signalling(message: JsonObject) {
        socket?.send(message.toString())
    }

    private fun relayed(session: Session, body: JsonObject): JsonObject = buildJsonObject {
        body.forEach { (key, value) -> put(key, value) }
        put("to", session.peerId)
        put("roomType", session.roomType)
        session.roomId?.let { put("roomId", it) }
    }

    private val serverListener = object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) {
            val message = runCatching { JSON.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return
            enqueue { onServerMessage(message) }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            enqueue { onServerGone() }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            enqueue { onServerGone() }
        }
    }

    private fun enqueue(work: () -> Unit) {
        // Disabled in custom slim build
    }

    private fun onServerGone() {
        // Disabled in custom slim build
    }

    private fun onServerMessage(message: JsonObject) {
        // Disabled in custom slim build
    }

    private fun publishPeers() = listener.onPeers(peers.values.sortedBy { it.name.lowercase(Locale.ROOT) })

    private fun usesRtc(peerRtc: Boolean) = rtc != null && peerRtc

    private fun rtcEvents(session: Session) = object : PairDropRtc.Events {
        override fun onSignal(signal: JsonObject) {
            signalling(
                relayed(
                    session,
                    buildJsonObject {
                        signal.forEach { (key, value) -> put(key, value) }
                        put("type", "signal")
                    },
                ),
            )
        }

        override fun onOpen() {
            session.open = true
            runCatching {
                session.sendText(buildJsonObject { put("type", "display-name-changed"); put("displayName", displayName) })
            }
        }

        override fun onText(text: String) {
            val message = runCatching { JSON.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return
            enqueue { onPeerMessage(session, message) }
        }

        override fun onBytes(bytes: ByteArray) {
            enqueue { onChunk(session, bytes) }
        }

        override fun onClosed() {
            session.open = false
        }
    }

    private fun onSignal(message: JsonObject) {
        // Disabled in custom slim build
    }

    /** A transfer message the server passed along, on a server that relays. */
    // ---- receiving --------------------------------------------------------

    private fun onPeerMessage(session: Session, message: JsonObject) {
        // Disabled in custom slim build
    }

    private fun onChunk(session: Session, bytes: ByteArray) {
        // Disabled in custom slim build
    }

    // ---- sending ----------------------------------------------------------

    /** Why a send ended. */
    enum class SendResult { SENT, DECLINED, UNREACHABLE, FAILED }

    /** Sends [files] to [peerId], blocking until the last one is through or something refused. */
    fun send(peerId: String, files: List<SendFile>): SendResult {
        val session = sessions[peerId] ?: return SendResult.UNREACHABLE
        if (!waitOpen(session)) return SendResult.UNREACHABLE
        val answer = CountDownLatch(1)
        session.answer = answer
        session.accepted = false
        session.sendText(
            buildJsonObject {
                put("type", "request")
                putJsonArray("header") {
                    files.forEach { file ->
                        addJsonObject {
                            put("name", file.name)
                            put("mime", file.type)
                            put("size", file.size)
                        }
                    }
                }
                put("totalSize", files.sumOf { it.size })
                put("imagesOnly", files.all { it.type.startsWith("image/") })
                put("thumbnailDataUrl", "")
            },
        )
        if (!answer.await(ANSWER_TIMEOUT_SEC, TimeUnit.SECONDS)) return SendResult.DECLINED
        if (!session.accepted) return SendResult.DECLINED
        for (file in files) {
            if (!sendFile(session, file)) return SendResult.FAILED
        }
        return SendResult.SENT
    }

    private fun waitOpen(session: Session): Boolean {
        return false
    }

    private fun sendFile(session: Session, file: SendFile): Boolean {
        return false
    }

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.long(key: String): Long? = (get(key) as? JsonPrimitive)?.longOrNull
    private fun JsonObject.bool(key: String): Boolean? = (get(key) as? JsonPrimitive)?.booleanOrNull

    /** An empty array in place of a missing one. */
    private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()

    companion object {
        const val DEFAULT_SERVER = "https://pairdrop.net"
        private const val IP_ROOM = "ip"
        private const val CHUNK = 64_000
        private const val PARTITION = 1_000_000L
        private const val REPORT_EVERY = 256 * 1024L
        private const val PROGRESS_STEP = 0.02
        private const val ANSWER_TIMEOUT_SEC = 120L
        private const val STEP_TIMEOUT_SEC = 60L
        private const val OPEN_TIMEOUT_MS = 15_000L
        private const val OPEN_POLL_MS = 100L
        private const val MAX_FILES = 1_000
        private const val MAX_NAME = 80
        private const val NORMAL_CLOSURE = 1000
        private val JSON = Json { ignoreUnknownKeys = true }
    }
}

/** Reads what [PairDropClient] hands a WebRTC bridge out of a `signal`: an SDP's type and text. */
fun JsonObject.pairDropSdp(): Pair<String, String>? {
        return null
    }

/** A signal's ICE candidate: its `sdpMid`, `sdpMLineIndex` and text. */
fun JsonObject.pairDropIce(): Triple<String?, Int, String>? {
        return null
    }
