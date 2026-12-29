package eu.kanade.tachiyomi.network

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Bridges OkHttp's cookies with Android's WebView/CookieManager so challenges solved in a
 * WebView are immediately visible to network requests and vice versa.
 */
class AndroidCookieJar : CookieJar {

    private val manager: CookieManager? by lazy {
        runCatching {
            CookieManager.getInstance().apply { setAcceptCookie(true) }
        }.getOrNull()
    }

    private val fallbackStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val cm = manager
        if (cm != null && cookies.isNotEmpty()) {
            val urlString = url.toString()
            cookies.forEach { cookie ->
                runCatching { cm.setCookie(urlString, cookie.toString()) }
            }
            return
        }

        val list = fallbackStore.getOrPut(url.host) { mutableListOf() }
        synchronized(list) {
            cookies.forEach { cookie ->
                list.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
                list.add(cookie)
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = get(url)

    fun get(url: HttpUrl): List<Cookie> {
        val cm = manager
        if (cm != null) {
            val raw = runCatching { cm.getCookie(url.toString()) }.getOrNull().orEmpty()
            if (raw.isBlank()) return emptyList()
            return raw.split(";").mapNotNull { part ->
                val trimmed = part.trim()
                if (trimmed.isEmpty()) null else Cookie.parse(url, trimmed)
            }
        }

        val list = fallbackStore[url.host] ?: return emptyList()
        val now = System.currentTimeMillis()
        return synchronized(list) {
            list.filter { it.matches(url) && it.expiresAt > now }
        }
    }

    fun remove(url: HttpUrl, cookieNames: List<String>? = null, maxAge: Int = -1): Int {
        val cm = manager
        if (cm != null) {
            val raw = runCatching { cm.getCookie(url.toString()) }.getOrNull() ?: return 0
            if (raw.isBlank()) return 0
            val urlString = url.toString()
            return raw.split(";")
                .map { it.substringBefore("=").trim() }
                .filter { it.isNotEmpty() }
                .filter { cookieNames == null || it in cookieNames }
                .onEach { name ->
                    runCatching { cm.setCookie(urlString, "$name=;Max-Age=$maxAge;Path=/") }
                }
                .count()
        }

        val list = fallbackStore[url.host] ?: return 0
        return synchronized(list) {
            val before = list.size
            list.removeAll { cookie ->
                cookieNames == null || cookie.name in cookieNames
            }
            before - list.size
        }
    }

    fun removeAll() {
        fallbackStore.clear()
        runCatching { manager?.removeAllCookies(null) }
    }

    fun flush() {
        runCatching { manager?.flush() }
    }
}
