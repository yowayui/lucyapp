package eu.kanade.tachiyomi.network

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import app.lucy.data.source.NetworkClient
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor
import eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

open class NetworkHelper(val context: Context) {

    private val fallbackCookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val cookieManager: CookieManager? by lazy {
        runCatching {
            CookieManager.getInstance().apply { setAcceptCookie(true) }
        }.getOrNull()
    }

    private val cachedUserAgent: String by lazy {
        runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }

    val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val cm = cookieManager
            if (cm != null) {
                val urlString = url.toString()
                cookies.forEach { cookie ->
                    cm.setCookie(urlString, cookie.toString())
                }
                return
            }
            val host = url.host
            val list = fallbackCookieStore.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                cookies.forEach { cookie ->
                    list.removeAll { it.name == cookie.name }
                    list.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val cm = cookieManager
            if (cm != null) {
                val raw = cm.getCookie(url.toString()).orEmpty()
                if (raw.isBlank()) return emptyList()
                return raw.split(";").mapNotNull { part ->
                    val trimmed = part.trim()
                    if (trimmed.isEmpty()) null else Cookie.parse(url, trimmed)
                }
            }
            val host = url.host
            val list = fallbackCookieStore[host] ?: return emptyList()
            return synchronized(list) {
                list.filter { it.expiresAt > System.currentTimeMillis() }
            }
        }
    }

    open val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(NetworkClient.customDns)
            .cookieJar(cookieJar)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(UncaughtExceptionInterceptor())
            .addInterceptor(UserAgentInterceptor { defaultUserAgentProvider() })
            .addInterceptor(NetworkClient.defaultHeadersInterceptor)
            .addInterceptor(CloudflareInterceptor())
            .build()
    }

    open val cloudflareClient: OkHttpClient get() = client

    open fun defaultUserAgentProvider(): String = cachedUserAgent
}
