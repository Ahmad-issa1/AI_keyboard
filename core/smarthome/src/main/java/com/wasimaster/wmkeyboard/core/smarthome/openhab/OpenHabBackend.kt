package com.wasimaster.wmkeyboard.core.smarthome.openhab

import com.wasimaster.wmkeyboard.core.homeassistant.HaCommandException
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntity
import com.wasimaster.wmkeyboard.core.homeassistant.HaInstance
import com.wasimaster.wmkeyboard.core.homeassistant.HaPhase
import com.wasimaster.wmkeyboard.core.homeassistant.HaServiceCall
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeAccount
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeFeature
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeKind
import com.wasimaster.wmkeyboard.core.smarthome.BaseBackend
import com.wasimaster.wmkeyboard.core.smarthome.HomeHttp
import com.wasimaster.wmkeyboard.core.smarthome.obj
import com.wasimaster.wmkeyboard.core.smarthome.parseJson
import com.wasimaster.wmkeyboard.core.smarthome.str
import kotlinx.coroutines.CoroutineScope
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * openHAB as a [HomeBackend]: `/rest/items` once, then the server-sent
 * events of item state changes. The API token goes as a bearer; blank
 * means the server lets LAN clients in without one.
 */
class OpenHabBackend(
    key: String,
    initial: HomeAccount,
    private val http: HomeHttp,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) : BaseBackend(key, HomeKind.OPENHAB, initial, scope) {

    override val features: Set<HomeFeature> = setOf(HomeFeature.LIVE, HomeFeature.OPEN_IN_APP)

    private val items = ConcurrentHashMap<String, OhItem>()

    private fun base(): String {
        return ""
    }

    private fun headers(): Map<String, String> = HomeHttp.bearer(account.apiKey) + ("Accept" to "application/json")

    /** Thrown inside the stream's callback when the item list changed, so the session reloads it. */
    private class Reload : IOException("items changed")

    override suspend fun session() {
        // Disabled in custom slim build
    }

    override suspend fun callService(call: HaServiceCall) {
        // Disabled in custom slim build
    }

    override suspend fun states(): Map<String, HaEntity> {
        return emptyMap()
    }

    override fun webUrl(entityId: String?): String? = runCatching { base() }.getOrNull()

    private companion object {
        const val MS_PER_SECOND = 1000L
    }
}
