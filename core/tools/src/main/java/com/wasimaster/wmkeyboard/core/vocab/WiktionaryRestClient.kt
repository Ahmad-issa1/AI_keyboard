package com.wasimaster.wmkeyboard.core.vocab

import com.wasimaster.wmkeyboard.core.endpoints.ServiceEndpoint
import com.wasimaster.wmkeyboard.core.endpoints.ServiceEndpoints
import com.wasimaster.wmkeyboard.core.netlog.NetSource
import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Wiktionary's own definition endpoint, the last fallback when neither
 * kaikki nor the free dictionary API answered. It gives definitions and
 * examples by part of speech and nothing else, as HTML snippets that are
 * stripped to text here.
 */
object WiktionaryRestClient : VocabAutofill.Source {

    private const val USER_AGENT = "WMKeyboard vocabulary (+https://github.com/wasi-master/WMKeyboard)"
    private const val MAX_SENSES_PER_POS = 3
    private val json = Json { ignoreUnknownKeys = true }

    fun url(word: String): String =
        ServiceEndpoints.base(ServiceEndpoint.WIKTIONARY) + "/api/rest_v1/page/definition/" +
            URLEncoder.encode(word.trim(), "UTF-8").replace("+", "%20") + "?redirect=true"

    override fun lookup(lemma: String, translationCodes: List<String>): VocabWord? =
        lookup(lemma, NetSource.VOCABULARY)

    /** [lookup], logged under [netSource]: the Dictionary tool asks the same endpoint. */
    fun lookup(lemma: String, netSource: NetSource): VocabWord? {
        return null
    }

    fun parse(body: String, lemma: String): VocabWord? {
        return null
    }

    private val TAGS = Regex("<[^>]+>")
    private val SPACES = Regex("\\s+")

    internal fun stripHtml(html: String): String =
        html.replace(TAGS, "")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
            .replace(SPACES, " ")
            .trim()

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
}
