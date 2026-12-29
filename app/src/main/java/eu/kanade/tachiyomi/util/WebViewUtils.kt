package eu.kanade.tachiyomi.util

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import okhttp3.Headers
import java.util.Locale

private val CHROME_VERSION_REGEX = Regex("""Chrome/(\d+)(\.[\d.]+)?""")

private val GREASEY_CHARS = listOf(" ", "(", ":", "-", ".", "/", ")", ";", "=", "?", "_")
private val GREASED_VERSIONS = listOf("8", "99", "24")
private val BRAND_ORDERS = listOf(
    intArrayOf(0, 1, 2),
    intArrayOf(0, 2, 1),
    intArrayOf(1, 0, 2),
    intArrayOf(1, 2, 0),
    intArrayOf(2, 0, 1),
    intArrayOf(2, 1, 0),
)

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
fun WebView.configureForChallenge() {
    with(settings) {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        setSupportMultipleWindows(true)
        cacheMode = WebSettings.LOAD_DEFAULT
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    }
    CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(this@configureForChallenge, true)
    }
}

/**
 * Sets the user agent along with matching client-hint metadata so Chromium's Sec-CH-UA
 * headers don't advertise the WebView brand while the UA claims to be Chrome.
 */
fun WebView.setChallengeUserAgent(userAgent: String?) {
    val ua = userAgent?.trim().orEmpty()
    if (ua.isEmpty()) return
    settings.userAgentString = ua

    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
    val versionMatch = CHROME_VERSION_REGEX.find(ua) ?: return
    val majorVersion = versionMatch.groupValues[1]
    val fullVersion = majorVersion + versionMatch.groupValues[2].ifEmpty { ".0.0.0" }

    runCatching {
        val metadata = WebSettingsCompat.getUserAgentMetadata(settings)
        val hintFullVersion = metadata.fullVersion
            ?.takeIf { it.substringBefore('.') == majorVersion }
            ?: fullVersion
        val brandVersions = chromeBrandVersions(majorVersion.toInt(), hintFullVersion).map { (brand, major, full) ->
            UserAgentMetadata.BrandVersion.Builder()
                .setBrand(brand)
                .setMajorVersion(major)
                .setFullVersion(full)
                .build()
        }
        val builder = UserAgentMetadata.Builder(metadata)
            .setBrandVersionList(brandVersions)
            .setFullVersion(hintFullVersion)
            .setMobile("Mobile" in ua)
        WebSettingsCompat.setUserAgentMetadata(settings, builder.build())
    }
}

private fun chromeBrandVersions(major: Int, fullVersion: String): List<Triple<String, String, String>> {
    val greaseVersion = GREASED_VERSIONS[major % GREASED_VERSIONS.size]
    val first = GREASEY_CHARS[major % GREASEY_CHARS.size]
    val second = GREASEY_CHARS[(major + 1) % GREASEY_CHARS.size]
    val grease = "Not${first}A${second}Brand"
    val order = BRAND_ORDERS[major % BRAND_ORDERS.size]
    val brands = arrayOfNulls<Triple<String, String, String>>(3)
    brands[order[0]] = Triple(grease, greaseVersion, "$greaseVersion.0.0.0")
    brands[order[1]] = Triple("Chromium", "$major", fullVersion)
    brands[order[2]] = Triple("Google Chrome", "$major", fullVersion)
    return brands.requireNoNulls().toList()
}

fun Headers.toWebViewHeaders(): Map<String, String> {
    return this
        .filter { (name, value) -> isRequestHeaderSafe(name, value) }
        .groupBy(keySelector = { (name, _) -> name }) { (_, value) -> value }
        .mapValues { it.value.firstOrNull().orEmpty() }
}

private fun isRequestHeaderSafe(name: String, value: String): Boolean {
    val lowerName = name.lowercase(Locale.ENGLISH)
    val lowerValue = value.lowercase(Locale.ENGLISH)
    if (lowerName in UNSAFE_HEADER_NAMES) return false
    if (lowerName.startsWith("proxy-")) return false
    if (lowerName == "connection" && lowerValue == "upgrade") return false
    return true
}

private val UNSAFE_HEADER_NAMES = setOf(
    "content-length",
    "content-type",
    "host",
    "trailer",
    "te",
    "upgrade",
    "cookie2",
    "keep-alive",
    "transfer-encoding",
    "set-cookie",
    // Renderer is killed if it doesn't match the request initiator.
    "origin",
    // Let WebView negotiate its own encoding.
    "accept-encoding",
)
