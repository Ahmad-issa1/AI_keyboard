package com.wasimaster.wmkeyboard.core.homeassistant.backend

import com.wasimaster.wmkeyboard.core.homeassistant.HaAgent
import com.wasimaster.wmkeyboard.core.homeassistant.HaAssistReply
import com.wasimaster.wmkeyboard.core.homeassistant.HaAuth
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntity
import com.wasimaster.wmkeyboard.core.homeassistant.HaHttp
import com.wasimaster.wmkeyboard.core.homeassistant.HaHttpException
import com.wasimaster.wmkeyboard.core.homeassistant.HaInstance
import com.wasimaster.wmkeyboard.core.homeassistant.HaNotConnectedException
import com.wasimaster.wmkeyboard.core.homeassistant.HaPhase
import com.wasimaster.wmkeyboard.core.homeassistant.HaRegistry
import com.wasimaster.wmkeyboard.core.homeassistant.HaRest
import com.wasimaster.wmkeyboard.core.homeassistant.HaServiceCall
import com.wasimaster.wmkeyboard.core.homeassistant.HaSocket
import com.wasimaster.wmkeyboard.core.homeassistant.HaTokens
import com.wasimaster.wmkeyboard.core.homeassistant.HaTransport
import com.wasimaster.wmkeyboard.core.homeassistant.HaUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.io.IOException

/**
 * How a Home Assistant credential is read: the home address is the
 * credential's own, the remote one and the sign-in tokens live in `extra`,
 * and a pasted long-lived token is the credential's key.
 */
object HaConnection {

    /** The addresses to try, in order. */
    fun candidates(account: HomeAccount): List<HaUrl> {
        return emptyList()
    }

    /** The tokens the credential holds, or null when nothing is signed in. */
    fun tokens(account: HomeAccount): HaTokens? {
        return null
    }

    /** The `extra` entries a fresh sign-in writes, over whatever the credential had. */
    fun withTokens(extra: Map<String, String>, tokens: HaTokens): Map<String, String> = extra + mapOf(
        HomeKeys.ACCESS_TOKEN to tokens.accessToken,
        HomeKeys.REFRESH_TOKEN to tokens.refreshToken.orEmpty(),
        HomeKeys.EXPIRES_AT to tokens.expiresAtMs.toString(),
    ) - HomeKeys.AUTH_STATE

    /** Signed out: the tokens go, the addresses stay. */
    fun withoutTokens(extra: Map<String, String>): Map<String, String> =
        extra - HomeKeys.ACCESS_TOKEN - HomeKeys.REFRESH_TOKEN - HomeKeys.EXPIRES_AT - HomeKeys.AUTH_STATE

    /** Whether two credentials name the same server and sign-in, so a connection can be kept. */
    fun sameConnection(a: HomeAccount, b: HomeAccount): Boolean =
        candidates(a) == candidates(b) && tokens(a) == tokens(b) && a.extra(HomeKeys.INSTANCE_ID) == b.extra(HomeKeys.INSTANCE_ID)
}

/**
 * Home Assistant as a [HomeBackend]: the WebSocket for the live stream and
 * commands, REST when the socket is down, a token refresh ahead of expiry,
 * and the registry, instance and agents fetched once the socket is up. One
 * instance per listed home; the hub owns when it runs.
 *
 * [onTokens] is told about every refreshed token so the owner can persist it;
 * the backend keeps using the new one either way.
 */
@Suppress("detekt.TooManyFunctions")
class HaBackend(
    override val key: String,
    initial: HomeAccount,
    private val transport: HaTransport,
    private val http: HaHttp,
    private val scope: CoroutineScope,
    private val onTokens: suspend (HaTokens) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
) : HomeBackend {

    override val kind: HomeKind = HomeKind.HOME_ASSISTANT
    override val features: Set<HomeFeature> = setOf(HomeFeature.ASSIST, HomeFeature.SNAPSHOT, HomeFeature.OPEN_IN_APP, HomeFeature.LIVE)

    @Volatile private var account = initial

    @Volatile private var tokens: HaTokens? = HaConnection.tokens(initial)

    @Volatile private var urlIndex = 0

    private val _phase = MutableStateFlow(HaPhase.OFFLINE)
    override val phase: StateFlow<HaPhase> = _phase.asStateFlow()

    private val _entities = MutableStateFlow<Map<String, HaEntity>>(emptyMap())
    override val entities: StateFlow<Map<String, HaEntity>> = _entities.asStateFlow()

    private val _changes = MutableSharedFlow<Set<String>>(extraBufferCapacity = CHANGE_BUFFER)
    override val changes: SharedFlow<Set<String>> = _changes.asSharedFlow()

    private val _registry = MutableStateFlow(HaRegistry())
    override val registry: StateFlow<HaRegistry> = _registry.asStateFlow()

    private val _instance = MutableStateFlow<HaInstance?>(null)
    override val instance: StateFlow<HaInstance?> = _instance.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    override val error: StateFlow<String?> = _error.asStateFlow()

    private val _agents = MutableStateFlow<List<HaAgent>>(emptyList())

    /** The conversation agents the server offers, for the Assist settings. */
    val agents: StateFlow<List<HaAgent>> = _agents.asStateFlow()

    /** The agent Assist asks; blank for the server's default. Set by the owner from its settings. */
    @Volatile var assistAgentId: String = ""

    private var socket: HaSocket? = null
    private var socketJobs: List<Job> = emptyList()
    private var afterAuthJob: Job? = null

    /** States over REST while the socket cannot connect; see [pollRest]. */
    private var restJob: Job? = null

    @Volatile private var restAnswers = false

    /** REST against whichever address the socket last reached, or the first candidate. */
    val rest: HaRest = HaRest(http, { activeUrl() }, { tokens?.accessToken })

    val connectedUrl: HaUrl? get() = socket?.connectedUrl

    val isLive: Boolean get() = socket?.isLive == true

    // ---- Lifecycle -----------------------------------------------------------

    override fun start() {
        // Disabled in custom slim build
    }

    override fun stop() {
        // Disabled in custom slim build
    }

    override fun refresh() {
        // Disabled in custom slim build
    }

    override fun clear() {
        // Disabled in custom slim build
    }

    override fun update(account: HomeAccount): Boolean {
        return false
    }

    /**
     * The states over plain REST every [REST_POLL_MS] while the socket keeps
     * failing: a proxy or a tunnel that passes HTTP but not WebSockets still
     * gets a panel. Ends when the socket comes up.
     */
    // ---- Addresses and tokens -----------------------------------------------

    private fun activeUrl(): HaUrl? {
        return null
    }

    /** The address the web links use, preferring the one that answers. */
    override fun webUrl(entityId: String?): String? {
        return null
    }

    /**
     * The access token to use now: the stored one, or a fresh one when the
     * stored one is about to expire. A refresh that fails with a 400 or 401
     * means the sign-in is dead; the socket then stops with TOKEN_REJECTED.
     */
    /** Once the socket is live: the registry, the instance, the agents. */
    // ---- Commands ------------------------------------------------------------

    override suspend fun callService(call: HaServiceCall) {
        // Disabled in custom slim build
    }

    override suspend fun states(): Map<String, HaEntity> {
        return emptyMap()
    }

    override suspend fun assist(text: String, language: String?, conversationId: String?): HaAssistReply {
        val agent = assistAgentId.takeIf { it.isNotBlank() }
        val s = socket
        if (s != null && s.isLive) {
            try {
                return s.conversation(text, language, agent, conversationId)
            } catch (_: HaNotConnectedException) {
                // REST below.
            }
        }
        return runInterruptible(Dispatchers.IO) { rest.conversation(text, language, agent, conversationId) }
    }

    override suspend fun snapshot(entityId: String): ByteArray = runInterruptible(Dispatchers.IO) { rest.cameraSnapshot(entityId).bytes }

    private companion object {
        const val CHANGE_BUFFER = 256
        const val BAD_REQUEST = 400
        const val REST_POLL_MS = 10_000L
        val RETRYING = setOf(HaPhase.CONNECTING, HaPhase.AUTHENTICATING, HaPhase.UNREACHABLE)
    }
}
