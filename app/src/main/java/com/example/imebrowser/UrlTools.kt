package com.example.imebrowser

import java.net.URLEncoder

/** Normalizes the address bar into a safe http(s) URL or a search URL. */
object UrlTools {

    private val HAS_SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
    private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d{1,5})?$")
    private val HOST_PORT = Regex("^[a-zA-Z0-9.-]+(:\\d{1,5})?$")

    fun normalize(raw: String): String? {
        var value = raw.trim()
        if (value.isEmpty()) return null

        if (value.startsWith("//")) {
            value = "https:$value"
        }

        if (HAS_SCHEME.containsMatchIn(value)) {
            val lower = value.lowercase()
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
            val authority = value.substringAfter("://").substringBefore('/')
            if (authority.isBlank()) return null
            return value
        }

        if (value.any { it.isWhitespace() }) return search(value)

        val hostPart = value.substringBefore('/').substringBefore('?').substringBefore('#')
        val isLocal = hostPart.equals("localhost", ignoreCase = true) ||
            hostPart.lowercase().startsWith("localhost:") ||
            hostPart == "10.0.2.2" ||
            IPV4.matches(hostPart)
        val looksLikeHost = hostPart.contains('.') &&
            hostPart.substringAfterLast('.').length >= 2 &&
            HOST_PORT.matches(hostPart)

        if (isLocal) return "http://$value"
        if (looksLikeHost) return "https://$value"

        // A bare word (or a Chinese phrase) is a search query.
        return search(value)
    }

    fun search(query: String): String =
        "https://www.baidu.com/s?wd=" + URLEncoder.encode(query, "UTF-8")

    fun isInternalUrl(url: String?): Boolean =
        url != null && (url.startsWith("https://ime.local/") || url == "about:blank")
}
