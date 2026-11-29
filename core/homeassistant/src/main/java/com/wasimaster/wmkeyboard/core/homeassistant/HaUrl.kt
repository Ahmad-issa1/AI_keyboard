package com.wasimaster.wmkeyboard.core.homeassistant

/**
 * A Home Assistant base address, normalised from whatever the user typed:
 * `homeassistant.local`, `192.168.1.5:8123`, `https://x.ui.nabu.casa`, or a
 * page address pasted from the browser. A bare host without a scheme is plain
 * HTTP on 8123 when it looks like a LAN name or address, and HTTPS on 443 when
 * it looks like a public domain, which is what a Nabu Casa or reverse-proxied
 * instance answers on.
 */
data class HaUrl(val scheme: String, val host: String, val port: Int) {

    val secure: Boolean get() = scheme == "https"

    private val defaultPort: Boolean get() = if (secure) port == HTTPS_PORT else port == HTTP_PORT

    private val hostForUrl: String get() = if (host.contains(':')) "[$host]" else host

    /** `scheme://host[:port]`, no trailing slash. */
    val base: String get() = if (defaultPort) "$scheme://$hostForUrl" else "$scheme://$hostForUrl:$port"

    /** The WebSocket API address. */
    val websocket: String get() = (if (secure) "wss" else "ws") + base.removePrefix(scheme) + "/api/websocket"

    fun api(path: String): String = base + "/api/" + path.trimStart('/')

    fun auth(path: String): String = base + "/auth/" + path.trimStart('/')

    /** Whether [other] names the same server, whatever the user typed. */
    fun sameServer(other: HaUrl?): Boolean = other != null && other.host == host && other.port == port

    override fun toString(): String = base

    companion object {
        const val DEFAULT_PORT = 8123
        private const val HTTP_PORT = 80
        private const val HTTPS_PORT = 443
        private const val MAX_PORT = 65535

        @Suppress("detekt.ReturnCount", "detekt.CyclomaticComplexMethod")
        fun parse(input: String): HaUrl? {
        return null
    }

        /** A public domain, as opposed to a LAN name or an IP address. */
        private val LAN_SUFFIXES = listOf(".local", ".lan", ".home", ".internal", ".localdomain", ".home.arpa")
    }
}
