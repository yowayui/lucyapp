package eu.kanade.tachiyomi.network.interceptor

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.ContextCompat
import eu.kanade.tachiyomi.network.AndroidCookieJar
import eu.kanade.tachiyomi.util.configureForChallenge
import eu.kanade.tachiyomi.util.setChallengeUserAgent
import eu.kanade.tachiyomi.util.toWebViewHeaders
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

internal object CloudflareChallengeDetector {
    private val BODY_MARKERS = listOf(
        "just a moment",
        "cf-chl",
        "challenge-platform",
        "cf-turnstile",
        "attention required! | cloudflare",
        "checking your browser",
        "enable javascript and cookies to continue",
        "verify you are human",
    )

    fun isChallenge(status: Int, headers: Headers, bodyPreview: String?): Boolean {
        if (headers["cf-mitigated"]?.equals("challenge", ignoreCase = true) == true) return true

        if (status != 403 && status != 503) return false

        val server = headers["Server"].orEmpty().lowercase(Locale.ENGLISH)
        val hasCloudflareMarkers = "cloudflare" in server ||
            headers["cf-ray"] != null ||
            headers["cf-chl-out"] != null
        if (!hasCloudflareMarkers) return false

        val contentType = headers["Content-Type"].orEmpty().lowercase(Locale.ENGLISH)
        if (contentType.isNotEmpty() && "html" !in contentType) return false

        if (headers["cf-chl-out"] != null) return true
        val preview = bodyPreview.orEmpty().lowercase(Locale.ENGLISH)
        return BODY_MARKERS.any { preview.contains(it) }
    }
}

class CloudflareInterceptor(
    private val context: Context,
    private val cookieJar: AndroidCookieJar,
    private val defaultUserAgentProvider: () -> String = {
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/130.0.0.0 Mobile Safari/537.36"
    },
) : Interceptor {

    private val executor = ContextCompat.getMainExecutor(context)

    // Requests to the same host wait for one challenge solve instead of opening many WebViews.
    private val hostLocks = ConcurrentHashMap<String, ReentrantReadWriteLock>()

    private val listenerScript = """
        addEventListener("message", ({data}) => {
            if (data?.source === "cloudflare-challenge") {
                mihon?.postMessage(data.event);
            }
        })
    """.trimIndent()

    // Fallback for challenge pages served with a 200 status, where onReceivedHttpError never runs.
    private val challengeProbeScript = """
        (function() {
            var title = (document.title || '').toLowerCase();
            var body = document.body ? (document.body.innerText || '').substring(0, 4096).toLowerCase() : '';
            var marker = document.querySelector(
                '#challenge-running, #challenge-stage, #cf-challenge-running, ' +
                '.cf-turnstile, iframe[src*="challenges.cloudflare.com"]'
            );
            return !!(
                title.indexOf('just a moment') >= 0 ||
                title.indexOf('attention required') >= 0 ||
                body.indexOf('checking your browser') >= 0 ||
                body.indexOf('verify you are human') >= 0 ||
                body.indexOf('enable javascript and cookies') >= 0 ||
                marker !== null
            );
        })()
    """.trimIndent()

    private val initWebView by lazy {
        runCatching { android.webkit.WebSettings.getDefaultUserAgent(context) }
    }

    private val supportsWebView: Boolean by lazy {
        runCatching {
            CookieManager.getInstance()
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_WEBVIEW)
        }.getOrDefault(false)
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val lock = hostLocks.computeIfAbsent(request.url.host) { ReentrantReadWriteLock() }

        val (response, clearance) = lock.read {
            val response = chain.proceed(request)
            if (!shouldIntercept(response)) return response
            response to clearance(request.url)
        }

        lock.write {
            // Another request may have solved the challenge while this one waited.
            if (isCleared(request.url, clearance)) {
                response.close()
            } else {
                if (!prepareWebView()) return response
                solve(request, response, clearance)
            }
        }

        return chain.proceed(request)
    }

    private fun shouldIntercept(response: Response): Boolean {
        if (response.request.method == "HEAD") return false
        if (CloudflareChallengeDetector.isChallenge(response.code, response.headers, null)) {
            return true
        }
        val status = response.code
        if (status != 403 && status != 503) return false
        val server = response.header("Server").orEmpty().lowercase(Locale.ENGLISH)
        if ("cloudflare" !in server && response.header("cf-ray") == null) return false
        val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.ENGLISH)
        if (contentType.isNotEmpty() && "html" !in contentType) return false
        val preview = runCatching { response.peekBody(16 * 1024).string() }.getOrNull()
        return CloudflareChallengeDetector.isChallenge(status, response.headers, preview)
    }

    private fun clearance(url: HttpUrl): String? {
        return cookieJar.get(url).firstOrNull { it.name == "cf_clearance" }?.value
    }

    private fun isCleared(url: HttpUrl, previousClearance: String?): Boolean {
        val current = clearance(url)
        return !current.isNullOrBlank() && current != previousClearance
    }

    private fun prepareWebView(): Boolean {
        if (!supportsWebView) return false
        return initWebView.isSuccess
    }

    private fun solve(request: Request, response: Response, previousClearance: String?) {
        try {
            response.close()
            cookieJar.remove(request.url, listOf("cf_clearance"), 0)
            resolveWithWebView(request, previousClearance)
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException(e)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun resolveWithWebView(originalRequest: Request, originalClearance: String?) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw IOException("Cloudflare challenge cannot be solved on the main thread")
        }

        val latch = CountDownLatch(1)
        var webview: WebView? = null

        var challengeFound = false
        var cloudflareBypassed = false
        var challengeFailed = false
        var isRenderProcessGone = false

        val origRequestUrl = originalRequest.url.toString()
        val challengeUrl = if (originalRequest.method == "GET") {
            origRequestUrl
        } else {
            originalRequest.url.newBuilder().encodedPath("/").query(null).fragment(null).build().toString()
        }
        val requestHeaders = originalRequest.headers.toWebViewHeaders()
        val challengeHeaders = requestHeaders
            .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
            .toMutableMap()
            .apply {
                put(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
                )
            }

        executor.execute {
            webview = runCatching {
                WebView(context).apply {
                    configureForChallenge()
                    setChallengeUserAgent(
                        originalRequest.header("User-Agent") ?: defaultUserAgentProvider()
                    )

                    fun onChallengeEvent(event: String) {
                        when (event) {
                            // The challenge needs a user tap; let the app show its WebView dialog.
                            "interactiveBegin" -> latch.countDown()
                            "fail" -> {
                                challengeFailed = true
                                latch.countDown()
                            }
                        }
                    }

                    addJavascriptInterface(
                        object {
                            @Suppress("unused")
                            @JavascriptInterface
                            fun postMessage(event: String) = executor.execute { onChallengeEvent(event) }
                        },
                        "mihon",
                    )

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            if (!challengeFailed && isCleared(originalRequest.url, originalClearance)) {
                                cloudflareBypassed = true
                                runCatching { CookieManager.getInstance().flush() }
                                latch.countDown()
                            }

                            if (url == challengeUrl) {
                                if (challengeFound) {
                                    if (!challengeFailed) {
                                        view.evaluateJavascript(listenerScript, null)
                                    }
                                } else {
                                    view.evaluateJavascript(challengeProbeScript) { result ->
                                        if (challengeFailed || cloudflareBypassed) {
                                            return@evaluateJavascript
                                        }
                                        if (result == "true") {
                                            challengeFound = true
                                            view.evaluateJavascript(listenerScript, null)
                                        } else {
                                            latch.countDown()
                                        }
                                    }
                                }
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                val cfMitigated = errorResponse?.responseHeaders
                                    ?.entries
                                    ?.firstOrNull { it.key.equals("cf-mitigated", ignoreCase = true) }
                                    ?.value
                                if (cfMitigated.equals("challenge", ignoreCase = true)) {
                                    challengeFound = true
                                } else if (isChallengeResponse(errorResponse)) {
                                    challengeFound = true
                                } else {
                                    latch.countDown()
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                latch.countDown()
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView,
                            detail: RenderProcessGoneDetail,
                        ): Boolean {
                            Log.e(
                                "CloudflareInterceptor",
                                "WebView renderer gone during challenge: crashed=${detail.didCrash()}, host=${originalRequest.url.host}",
                            )
                            isRenderProcessGone = true
                            latch.countDown()
                            return true
                        }
                    }

                    loadUrl(challengeUrl, challengeHeaders)
                }
            }.onFailure {
                Log.e("CloudflareInterceptor", "Failed to create WebView for challenge", it)
                latch.countDown()
            }.getOrNull()
        }

        val completed = latch.await(CHALLENGE_TIMEOUT_SECONDS, TimeUnit.SECONDS)

        executor.execute {
            webview?.let { view ->
                if (!isRenderProcessGone) {
                    runCatching { view.removeJavascriptInterface("mihon") }
                    runCatching { view.stopLoading() }
                }
                runCatching { view.destroy() }
            }
            if (cloudflareBypassed) {
                runCatching { cookieJar.flush() }
            }
        }

        if (!completed || !cloudflareBypassed) {
            cookieJar.remove(originalRequest.url, listOf("cf_clearance"), 0)
            throw IOException("Cloudflare verification required. Solve it in WebView and retry.")
        }
    }

    private fun isChallengeResponse(response: WebResourceResponse?): Boolean {
        if (response == null) return false
        val headers = response.responseHeaders.orEmpty()
        val server = headers.entries
            .firstOrNull { it.key.equals("server", ignoreCase = true) }
            ?.value
            .orEmpty()
            .lowercase(Locale.ENGLISH)
        return "cloudflare" in server && response.statusCode in listOf(403, 503)
    }

    private companion object {
        const val CHALLENGE_TIMEOUT_SECONDS = 35L
    }
}
