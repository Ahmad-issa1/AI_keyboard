package com.wasimaster.wmkeyboard.core.smarthome.switchbot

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
import com.wasimaster.wmkeyboard.core.smarthome.HomeJson
import com.wasimaster.wmkeyboard.core.smarthome.int
import com.wasimaster.wmkeyboard.core.smarthome.obj
import com.wasimaster.wmkeyboard.core.smarthome.slug
import com.wasimaster.wmkeyboard.core.smarthome.str
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import okio.ByteString.Companion.encodeUtf8
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** A refusal SwitchBot put in a 200 reply: a `statusCode` other than 100. */
class SwitchBotException(val code: Int?, message: String) : IOException(if (code == null) message else "$code: $message") {
    /** The device, or the hub it talks through, is out of reach. */
    val offline: Boolean get() = code == DEVICE_OFFLINE || code == HUB_OFFLINE

    companion object {
        const val DEVICE_OFFLINE = 161
        const val HUB_OFFLINE = 171
    }
}

/** SwitchBot's v1.1 signature: Base64 of HMAC-SHA256 over token, time and nonce, keyed with the secret. */
object SwitchBotSign {
    fun sign(token: String, secret: String, t: Long, nonce: String): String =
        (token + t + nonce).encodeUtf8().hmacSha256(secret.encodeUtf8()).base64()
}

/**
 * SwitchBot as a [HomeBackend]: the cloud API v1.1 with the token and secret
 * key from the SwitchBot app's developer options. Polled while the backend
 * runs: the API's webhook needs a public server. Physical devices, the
 * infrared remotes a hub learnt (drawn as switches that remember what the
 * keyboard last sent), and manual scenes. SwitchBot has no rooms.
 *
 * The API allows 10,000 calls a day per account, and a status is one call
 * per device, so the poll is once a minute and skips what reports nothing.
 */
class SwitchBotBackend(
    key: String,
    initial: HomeAccount,
    private val http: HomeHttp,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val pollMs: Long = POLL_MS,
    private val base: String = API,
) : BaseBackend(key, HomeKind.SWITCHBOT, initial, scope) {

    override val features: Set<HomeFeature> = emptySet()

    /** Entity id to the device it came from. */
    private val devices = ConcurrentHashMap<String, SbDevice>()

    /** The devices by id with their last status, in list order. */
    private val byId = LinkedHashMap<String, SbDevice>()
    private val scenes = ConcurrentHashMap<String, SbScene>()

    /** What the keyboard last sent each infrared remote. */
    private val assumed = ConcurrentHashMap<String, Boolean>()

    override fun sameConnection(a: HomeAccount, b: HomeAccount): Boolean = a.apiKey == b.apiKey && a.extra(HomeKeys.SECRET) == b.extra(HomeKeys.SECRET)

    private fun headers(): Map<String, String> {
        return emptyMap()
    }

    /** The reply of one call, `statusCode` 100; a 401 (a bad token, or the day's calls used up) throws through [com.wasimaster.wmkeyboard.core.smarthome.HomeReply.require]. */
    private fun checked(text: String): String {
        return ""
    }

    private suspend fun get(path: String): String = checked(http.get("$base$path", headers()).require())

    private suspend fun post(path: String, json: String): String = checked(http.postJson("$base$path", json, headers()).require())

    // ---- Session -------------------------------------------------------------------

    override suspend fun session() {
        // Disabled in custom slim build
    }

    // ---- Commands ----------------------------------------------------------------------

    override suspend fun callService(call: HaServiceCall) {
        // Disabled in custom slim build
    }

    /** One device list: the token and secret are accepted. */
    internal suspend fun check() {
        get("/devices")
    }

    override suspend fun states(): Map<String, HaEntity> {
        return emptyMap()
    }

    companion object {
        /** The cheapest proof the settings' Test can ask for. */
        suspend fun probe(http: HomeHttp, account: HomeAccount) = SwitchBotBackend(account.key, account, http, CoroutineScope(Job())).check()

        const val API = "https://api.switch-bot.com/v1.1"
        const val POLL_MS = 60_000L
        private const val OK = 100
        private const val CONFIRM_DELAY_MS = 2_000L
        private const val MS_PER_SECOND = 1000L
    }
}
