package com.jestk.browser.engine.adblock

/**
 * Derives an adblock resource type and a source URL for a WebView request.
 *
 * WebView does not expose the resource type, so it is inferred from request headers and the URL.
 * `Sec-Fetch-*` headers may be absent from `WebResourceRequest.requestHeaders`; CB-06 logs which
 * headers WebView actually supplies on a device. Pure Kotlin, never throws.
 */
object RequestClassifier {
    private val SCRIPT_EXT = setOf("js", "mjs")
    private val STYLE_EXT = setOf("css")
    private val IMAGE_EXT = setOf("png", "jpg", "jpeg", "gif", "webp", "avif", "svg", "ico", "bmp")
    private val FONT_EXT = setOf("woff", "woff2", "ttf", "otf", "eot")
    private val MEDIA_EXT = setOf("mp4", "webm", "m3u8", "mpd", "ts", "mp3", "m4a", "ogg", "aac")
    private val HTML_EXT = setOf("html", "htm")

    /**
     * The one type the request most likely has. A script, `fetch`, XHR and beacon all accept anything, so
     * there the method, the extension and the `Origin` header decide: WebView 159 shows the hook `Range` on
     * every audio and video request and `Origin` on every cross-origin XHR and CORS `fetch`, not on
     * classic scripts.
     *
     * Never a guess at several types: the lists have rules for everything of one type (`*$ping,3p`,
     * `*$script,3p,domain=…`), so a POST checked as a beacon too would lose every cross-origin POST,
     * YouTube's video with it (APP-600). A beacon looks like any other POST here and is checked as one.
     */
    fun type(
        url: String,
        isForMainFrame: Boolean,
        headers: Map<String, String>,
        method: String = "GET",
    ): RequestType {
        if (isForMainFrame) return RequestType.DOCUMENT
        fromFetchDest(header(headers, "Sec-Fetch-Dest"))?.let { return it }
        fromAccept(header(headers, "Accept"))?.let { return it }
        if (method.isNotEmpty() && !method.equals("GET", ignoreCase = true)) return RequestType.XMLHTTPREQUEST
        if (header(headers, "Range") != null) return RequestType.MEDIA
        fromExtension(url)?.let { return it }
        val scheme = url.substringBefore(':', "").lowercase()
        if (scheme == "ws" || scheme == "wss") return RequestType.WEBSOCKET
        if (!isHttp(url)) return RequestType.OTHER
        if (header(headers, "Origin") != null) return RequestType.XMLHTTPREQUEST
        val referer = header(headers, "Referer")?.trim()?.takeIf { isHttp(it) } ?: return RequestType.OTHER
        val isSameOrigin = origin(referer).equals(origin(url), ignoreCase = true)
        return if (isSameOrigin) RequestType.XMLHTTPREQUEST else RequestType.SCRIPT
    }

    /** `scheme://host:port` of an http(s) URL. */
    private fun origin(url: String): String {
        val end = url.indexOfAny(charArrayOf('/', '?', '#'), startIndex = url.indexOf("://") + 3)
        return if (end < 0) url else url.substring(0, end)
    }

    fun sourceUrl(
        url: String,
        isForMainFrame: Boolean,
        headers: Map<String, String>,
        tabUrl: String?,
    ): String {
        if (isForMainFrame) return url
        header(headers, "Referer")?.trim()?.takeIf { isHttp(it) }?.let { return it }
        header(headers, "Origin")?.trim()?.takeIf { isHttp(it) }?.let { return it.trimEnd('/') + "/" }
        return tabUrl?.takeIf { it.isNotBlank() } ?: url
    }

    private fun header(headers: Map<String, String>, name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    private fun isHttp(value: String): Boolean {
        val lower = value.lowercase()
        val rest = when {
            lower.startsWith("https://") -> lower.removePrefix("https://")
            lower.startsWith("http://") -> lower.removePrefix("http://")
            else -> return false
        }
        return rest.isNotEmpty() && rest[0] != '/'
    }

    private fun fromFetchDest(value: String?): RequestType? = when (value?.trim()?.lowercase()) {
        "document", "iframe", "frame", "embed", "object" -> RequestType.SUBDOCUMENT
        "script", "worker", "sharedworker", "serviceworker" -> RequestType.SCRIPT
        "style" -> RequestType.STYLESHEET
        "image" -> RequestType.IMAGE
        "font" -> RequestType.FONT
        "audio", "video", "track" -> RequestType.MEDIA
        "empty" -> RequestType.XMLHTTPREQUEST
        "report" -> RequestType.PING
        else -> null
    }

    private fun fromAccept(value: String?): RequestType? {
        val accept = value?.trim()?.lowercase() ?: return null
        return when {
            accept.startsWith("text/html") -> RequestType.SUBDOCUMENT
            accept.contains("text/css") -> RequestType.STYLESHEET
            accept.startsWith("image/") -> RequestType.IMAGE
            accept.startsWith("video/") || accept.startsWith("audio/") -> RequestType.MEDIA
            accept.startsWith("application/json") -> RequestType.XMLHTTPREQUEST
            else -> null
        }
    }

    private fun fromExtension(url: String): RequestType? {
        if (!isHttp(url)) return null
        val afterScheme = url.substringAfter("://")
        val path = afterScheme.substringBefore('#').substringBefore('?')
        val slash = path.indexOf('/')
        if (slash < 0) return null
        val file = path.substring(slash).substringAfterLast('/')
        val dot = file.lastIndexOf('.')
        if (dot < 0) return null
        val ext = file.substring(dot + 1).lowercase()
        return when (ext) {
            in SCRIPT_EXT -> RequestType.SCRIPT
            in STYLE_EXT -> RequestType.STYLESHEET
            in IMAGE_EXT -> RequestType.IMAGE
            in FONT_EXT -> RequestType.FONT
            in MEDIA_EXT -> RequestType.MEDIA
            in HTML_EXT -> RequestType.SUBDOCUMENT
            else -> null
        }
    }
}
