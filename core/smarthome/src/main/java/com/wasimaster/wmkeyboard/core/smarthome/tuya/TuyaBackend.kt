package com.wasimaster.wmkeyboard.core.smarthome.tuya

import com.wasimaster.wmkeyboard.core.homeassistant.HaArea
import com.wasimaster.wmkeyboard.core.homeassistant.HaCommandException
import com.wasimaster.wmkeyboard.core.homeassistant.HaDevice
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntity
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntityEntry
import com.wasimaster.wmkeyboard.core.homeassistant.HaInstance
import com.wasimaster.wmkeyboard.core.homeassistant.HaPhase
import com.wasimaster.wmkeyboard.core.homeassistant.HaRegistry
import com.wasimaster.wmkeyboard.core.homeassistant.HaServiceCall
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeAccount
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeFeature
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeKeys
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeKind
import com.wasimaster.wmkeyboard.core.smarthome.BaseBackend
import com.wasimaster.wmkeyboard.core.smarthome.HomeHttp
import com.wasimaster.wmkeyboard.core.smarthome.HomeHttpException
import com.wasimaster.wmkeyboard.core.smarthome.HomeJson
import com.wasimaster.wmkeyboard.core.smarthome.bool
import com.wasimaster.wmkeyboard.core.smarthome.int
import com.wasimaster.wmkeyboard.core.smarthome.num
import com.wasimaster.wmkeyboard.core.smarthome.obj
import com.wasimaster.wmkeyboard.core.smarthome.slug
import com.wasimaster.wmkeyboard.core.smarthome.str
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.ByteString.Companion.encodeUtf8
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** A refusal Tuya put in a 200 reply: `success` false with its own code and message. */
class TuyaException(val code: Int?, message: String) : IOException(if (code == null) message else "$code: $message")

/**
 * Tuya's request signature (the one in use since mid-2021): an uppercase
 * HMAC-SHA256, keyed with the Access Secret, over the Access ID, the access
 * token once there is one, the time, and a string naming the request.
 */
object TuyaSign {
    /** The method, the body's SHA-256, no signed headers, and the path with its query sorted by key. */
    fun stringToSign(method: String, path: String, query: Map<String, String>, body: String): String {
        return ""
    }

    fun sign(clientId: String, secret: String, accessToken: String, t: Long, stringToSign: String): String =
        (clientId + accessToken + t + stringToSign).encodeUtf8().hmacSha256(secret.encodeUtf8()).hex().uppercase()
}

/** The data centres a Tuya project can live in, as the Tuya Developer Platform names them. */
object TuyaRegions {
    data class Region(val id: String, val label: String, val host: String) {
        val base: String get() = "https://$host"
    }

    val all: List<Region> = listOf(
        Region("eu", "Central Europe", "openapi.tuyaeu.com"),
        Region("eu_w", "Western Europe", "openapi-weaz.tuyaeu.com"),
        Region("us", "Western America", "openapi.tuyaus.com"),
        Region("us_e", "Eastern America", "openapi-ueaz.tuyaus.com"),
        Region("in", "India", "openapi.tuyain.com"),
        Region("sg", "Singapore", "openapi-sg.iotbing.com"),
        Region("cn", "China", "openapi.tuyacn.com"),
    )

    /** The address a credential holds, as a base URL without a trailing slash. */
    fun base(url: String): String {
        return ""
    }
}

/**
 * Tuya (the Smart Life and Tuya Smart apps) as a [HomeBackend]: the cloud
 * OpenAPI of the user's own Tuya Developer Platform project, with their app
 * account linked to it. Polled while the backend runs, since Tuya's push
 * channel is a Pulsar subscription a phone cannot hold. Every device of the
 * linked account, rooms as areas, tap-to-run scenes as `scene.` entities.
 *
 * The credential carries the project's data centre as its address, its
 * Access Secret as the key and its Access ID in the extra. The access token
 * lasts two hours and is fetched again whenever Tuya calls it invalid; it is
 * never stored.
 */
class TuyaBackend(
    key: String,
    initial: HomeAccount,
    private val http: HomeHttp,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val pollMs: Long = POLL_MS,
) : BaseBackend(key, HomeKind.TUYA, initial, scope) {

    override val features: Set<HomeFeature> = emptySet()

    private data class Token(val access: String, val expiresAt: Long)

    @Volatile private var token: Token? = null

    /** Entity id to the device it came from, from the last list. */
    private val devices = ConcurrentHashMap<String, TuyaDevice>()
    private val scenes = ConcurrentHashMap<String, TuyaScene>()

    /** Specifications by device id: they do not change, so each is asked for once. */
    private val specs = ConcurrentHashMap<String, Pair<Map<String, TuyaSpec>, Set<String>>>()

    private var rooms: List<Pair<String, String>> = emptyList()
    private var roomOf: Map<String, String> = emptyMap()

    override fun update(account: HomeAccount): Boolean {
        return false
    }

    override fun sameConnection(a: HomeAccount, b: HomeAccount): Boolean =
        a.url == b.url && a.apiKey == b.apiKey && a.extra(HomeKeys.CLIENT_ID) == b.extra(HomeKeys.CLIENT_ID)

    // ---- Requests ------------------------------------------------------------------

    private val base: String get() = TuyaRegions.base(account.url)
    private val clientId: String get() = account.extra(HomeKeys.CLIENT_ID).orEmpty().trim()
    private val secret: String get() = account.apiKey.trim()

    /** A fresh token, or the one held while it has a minute left. A refused project is [HomeHttpException] 401, so the home shows as rejected. */
    private suspend fun accessToken(): String {
        return ""
    }

    /** One signed request; an invalid token is fetched again once. Returns the whole reply, `success` true. */
    // ---- Session ----------------------------------------------------------------------

    override suspend fun session() {
        // Disabled in custom slim build
    }

    private suspend fun loadDevices() = publishDevices(listDevices())

    /** Every page of the linked accounts' devices, each with its specification. */
    private suspend fun listDevices(): List<TuyaDevice> {
        return emptyList()
    }

    private fun publishDevices(list: List<TuyaDevice>) {
        // Disabled in custom slim build
    }

    // ---- Commands ------------------------------------------------------------------------

    override suspend fun callService(call: HaServiceCall) {
        // Disabled in custom slim build
    }

    /** The token, then one page of devices: the project's keys work and an app account is linked. */
    internal suspend fun check() {
        // Disabled in custom slim build
    }

    override suspend fun states(): Map<String, HaEntity> {
        return emptyMap()
    }

    companion object {
        /** The cheapest proof the settings' Test can ask for. */
        suspend fun probe(http: HomeHttp, account: HomeAccount) = TuyaBackend(account.key, account, http, CoroutineScope(Job())).check()

        /** Tuya's trial plan counts API calls by the month; twice a minute while the panel is open stays well inside it. */
        const val POLL_MS = 30_000L
        const val TOKEN_PATH = "/v1.0/token"
        const val DEVICES_PATH = "/v1.0/iot-01/associated-users/devices"

        /** Tuya's "token invalid": the token expired early or the project re-issued it. */
        private const val TOKEN_INVALID = 1010
        private const val PAGE_SIZE = 50
        private const val MAX_PAGES = 20
        private const val TOKEN_MARGIN_MS = 60_000L
        private const val DEFAULT_EXPIRY_S = 7200.0
        private const val CONFIRM_DELAY_MS = 1_000L
        private const val MS_PER_SECOND = 1000L
    }
}
