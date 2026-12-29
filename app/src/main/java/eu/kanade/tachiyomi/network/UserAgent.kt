package eu.kanade.tachiyomi.network

private const val FALLBACK_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/130.0.0.0 Mobile Safari/537.36"

private val ANDROID_CLAUSE = Regex(""";\s*Android [^)]*\)""")
private val WEBVIEW_VERSION_CLAUSE = Regex("""Version/[\d.]+\s+""")
private val CHROME_VERSION = Regex("""Chrome/(\d+)""")

/**
 * Turns the WebView's default user agent (which advertises itself as a WebView with
 * "; wv" and "Version/4.0") into the reduced Chrome user agent real Chrome sends.
 * Cloudflare and several sources reject or challenge the raw WebView marker.
 */
fun inferChromeUserAgent(rawUserAgent: String?): String {
    val raw = rawUserAgent?.trim().orEmpty()
    if (raw.isEmpty() || !CHROME_VERSION.containsMatchIn(raw)) return FALLBACK_USER_AGENT

    val normalized = raw
        .replace(ANDROID_CLAUSE, "; Android 10; K)")
        .replace(WEBVIEW_VERSION_CLAUSE, "")
        .replace("; wv)", ")")
        .replace("; wv;", ";")

    return if (CHROME_VERSION.containsMatchIn(normalized)) normalized else FALLBACK_USER_AGENT
}
