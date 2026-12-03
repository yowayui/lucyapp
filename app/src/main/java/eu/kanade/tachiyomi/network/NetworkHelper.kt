package eu.kanade.tachiyomi.network

import android.content.Context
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

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host
            val list = cookieStore.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                cookies.forEach { cookie ->
                    list.removeAll { it.name == cookie.name }
                    list.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val host = url.host
            val list = cookieStore[host] ?: return emptyList()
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
            .addInterceptor(CloudflareInterceptor())
            .build()
    }

    open val cloudflareClient: OkHttpClient get() = client

    open fun defaultUserAgentProvider(): String =
        "Mozilla/5.0 (Linux; Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0"
}
