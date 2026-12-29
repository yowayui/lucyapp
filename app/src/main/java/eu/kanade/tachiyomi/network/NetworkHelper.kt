package eu.kanade.tachiyomi.network

import android.content.Context
import android.webkit.WebSettings
import app.lucy.data.source.NetworkClient
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor
import eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

open class NetworkHelper(val context: Context) {

    val cookieJar = AndroidCookieJar()

    private val cachedUserAgent: String by lazy {
        inferChromeUserAgent(
            runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()
        )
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
            .addInterceptor(
                CloudflareInterceptor(
                    context = context,
                    cookieJar = cookieJar,
                    defaultUserAgentProvider = { defaultUserAgentProvider() },
                )
            )
            .build()
    }

    open val cloudflareClient: OkHttpClient get() = client

    open fun defaultUserAgentProvider(): String = cachedUserAgent
}
