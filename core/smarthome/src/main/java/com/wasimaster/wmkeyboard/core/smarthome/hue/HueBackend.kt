package com.wasimaster.wmkeyboard.core.smarthome.hue

import com.wasimaster.wmkeyboard.core.homeassistant.HaCommandException
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntity
import com.wasimaster.wmkeyboard.core.homeassistant.HaInstance
import com.wasimaster.wmkeyboard.core.homeassistant.HaPhase
import com.wasimaster.wmkeyboard.core.homeassistant.HaServiceCall
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeAccount
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeFeature
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeKeys
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeKind
import com.wasimaster.wmkeyboard.core.smarthome.BaseBackend
import com.wasimaster.wmkeyboard.core.smarthome.HomeHttp
import com.wasimaster.wmkeyboard.core.smarthome.obj
import com.wasimaster.wmkeyboard.core.smarthome.objects
import com.wasimaster.wmkeyboard.core.smarthome.str
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import java.io.IOException

/**
 * A Philips Hue bridge as a [HomeBackend]: CLIP v2 over the bridge's own
 * TLS, pinned to the certificate pairing saw, and its event stream for live
 * state. Lights, room group lights, scenes, and the motion, contact,
 * temperature, light level and battery resources of Hue sensors.
 */
class HueBackend(
    key: String,
    initial: HomeAccount,
    baseClient: OkHttpClient,
    scope: CoroutineScope,
    /** Told the certificate seen on a connection with no pin yet, to store it. */
    private val onCertificate: (String) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
) : BaseBackend(key, HomeKind.HUE, initial, scope) {

    override val features: Set<HomeFeature> = setOf(HomeFeature.LIVE)

    private val base: String get() = HueUrl.base(account.url) ?: ""

    @Volatile private var pin: String? = initial.extra(HomeKeys.CERT_SHA256)

    private val http = HomeHttp(
        HueTls.client(baseClient, pin) { seen ->
            if (pin == null) {
                pin = seen
                onCertificate(seen)
            }
        },
    )
    private val api = HueApi(http, { base }, { account.apiKey })

    @Volatile private var model = HueModel()

    override fun sameConnection(a: HomeAccount, b: HomeAccount): Boolean = a.url == b.url && a.apiKey == b.apiKey

    override suspend fun session() {
        // Disabled in custom slim build
    }

    /** Sensor resources are kept with their type, since one map holds them all. */
    private fun withType(r: JsonObject, type: String): JsonObject = if (r.str("type") == type) r else JsonObject(r + ("type" to kotlinx.serialization.json.JsonPrimitive(type)))

    /** One event of the stream: `update`, `add` or `delete`, each with a `data` array of partial resources. */
    override suspend fun callService(call: HaServiceCall) {
        // Disabled in custom slim build
    }

    override suspend fun states(): Map<String, HaEntity> {
        return emptyMap()
    }

    private companion object {
        const val MS_PER_SECOND = 1000L
    }
}
