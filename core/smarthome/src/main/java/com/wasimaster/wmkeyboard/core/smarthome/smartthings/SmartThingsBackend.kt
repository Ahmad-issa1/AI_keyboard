package com.wasimaster.wmkeyboard.core.smarthome.smartthings

import com.wasimaster.wmkeyboard.core.homeassistant.HaArea
import com.wasimaster.wmkeyboard.core.homeassistant.HaCommandException
import com.wasimaster.wmkeyboard.core.homeassistant.HaDevice
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntity
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntityEntry
import com.wasimaster.wmkeyboard.core.homeassistant.HaInstance
import com.wasimaster.wmkeyboard.core.homeassistant.HaPhase
import com.wasimaster.wmkeyboard.core.homeassistant.HaRegistry
import com.wasimaster.wmkeyboard.core.homeassistant.HaServiceCall
import com.wasimaster.wmkeyboard.core.homeassistant.HaTokens
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeAccount
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeFeature
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeKeys
import com.wasimaster.wmkeyboard.core.homeassistant.backend.HomeKind
import com.wasimaster.wmkeyboard.core.smarthome.BaseBackend
import com.wasimaster.wmkeyboard.core.smarthome.HomeHttp
import com.wasimaster.wmkeyboard.core.smarthome.HomeHttpException
import com.wasimaster.wmkeyboard.core.smarthome.slug
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap

/**
 * SmartThings as a [HomeBackend]: the cloud REST API, polled while the
 * backend runs, since events need a hosted SmartApp. Every device of the
 * account's locations, rooms as areas, scenes as `scene.` entities.
 *
 * The sign-in is OAuth ([SmartThingsAuth]) with the tokens in the
 * credential's extra, or a pasted personal access token as the key, which
 * SmartThings expires after a day.
 */
class SmartThingsBackend(
    key: String,
    initial: HomeAccount,
    private val http: HomeHttp,
    scope: CoroutineScope,
    private val clientId: String = "",
    private val clientSecret: String = "",
    private val onTokens: suspend (HaTokens) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val pollMs: Long = POLL_MS,
    private val base: String = API,
) : BaseBackend(key, HomeKind.SMARTTHINGS, initial, scope) {

    override val features: Set<HomeFeature> = emptySet()

    @Volatile private var tokens: HaTokens? = tokensOf(initial)

    /** Entity id to the device it came from, from the last list. */
    private val devices = ConcurrentHashMap<String, StDevice>()
    private val scenes = ConcurrentHashMap<String, SmartThingsMapping.StScene>()

    override fun update(account: HomeAccount): Boolean {
        return false
    }

    private fun tokensOf(a: HomeAccount): HaTokens? {
        return null
    }

    /** A token this backend refreshed comes back through the settings as the one in use; that is not a new sign-in. */
    override fun sameConnection(a: HomeAccount, b: HomeAccount): Boolean = a.apiKey == b.apiKey &&
        (a.extra(HomeKeys.ACCESS_TOKEN) == b.extra(HomeKeys.ACCESS_TOKEN) || b.extra(HomeKeys.ACCESS_TOKEN) == tokens?.accessToken)

    private suspend fun headers(): Map<String, String> {
        return emptyMap()
    }

    private suspend fun get(path: String): String = http.get("$base$path", headers()).require()

    // ---- Session -------------------------------------------------------------

    override suspend fun session() {
        // Disabled in custom slim build
    }

    private var rooms: List<Pair<String, String>> = emptyList()

    // ---- Commands ------------------------------------------------------------

    override suspend fun callService(call: HaServiceCall) {
        // Disabled in custom slim build
    }

    override suspend fun states(): Map<String, HaEntity> {
        return emptyMap()
    }

    companion object {
        const val API = "https://api.smartthings.com/v1"
        const val POLL_MS = 10_000L
        private const val CONFIRM_DELAY_MS = 1_200L
        private const val MS_PER_SECOND = 1000L
    }
}
