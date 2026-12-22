package app.lucy.data.source

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object NetworkClient {
    private fun ips(vararg addresses: String): List<InetAddress> =
        addresses.map { InetAddress.getByName(it) }

    private val LINKSAYA_IPS = ips("104.21.5.134", "172.67.133.125")
    private val WP_COM_IPS = ips("192.0.77.2")
    private val WP_COM_4_IPS = ips("192.0.78.24", "192.0.78.25")
    private val MANGADEX_IPS = ips("45.129.229.1", "45.129.229.2")
    private val KOMIKU_IPS = ips("104.21.24.176", "172.67.219.220")
    private val KOMIKU_IMAGE_IPS = ips("104.21.30.62", "172.67.172.50")
    private val KIRYUU_IPS = ips("104.21.69.249", "172.67.216.21")
    private val IKIRU_WTF_IPS = ips("104.21.48.71", "172.67.181.50")
    private val IKIRU_WS_IPS = ips("104.21.14.12", "172.67.133.188")
    private val IKIRU_APP_IPS = ips("104.21.16.206", "172.67.215.235")

    private val STATIC_HOSTS = mapOf(
        "mangapill.com" to ips("104.21.5.54", "172.67.133.1"),
        "cdn.readdetectiveconan.com" to ips("104.21.64.158", "172.67.186.172"),
        "weebcentral.com" to ips("104.21.32.126", "172.67.151.248"),
        "scans.lastation.us" to ips("104.21.94.250", "172.67.142.40"),
        "hot.planeptune.us" to ips("172.67.198.66", "104.21.36.180"),
        "temp.compsci88.com" to ips("172.67.183.54", "104.21.51.175"),
        "manhwatop.com" to ips("172.67.202.193", "104.21.77.2"),
        "c1.manhwatop.com" to ips("172.67.202.193", "104.21.77.2"),
        "c2.manhwatop.com" to ips("172.67.202.193", "104.21.77.2"),
        "c3.manhwatop.com" to ips("172.67.202.193", "104.21.77.2"),
        "c4.manhwatop.com" to ips("104.21.77.2", "172.67.202.193"),
        "c5.manhwatop.com" to ips("172.67.202.193", "104.21.77.2"),
        "mangadex.org" to MANGADEX_IPS,
        "api.mangadex.org" to MANGADEX_IPS,
        "uploads.mangadex.org" to MANGADEX_IPS,
        "dojing.net" to ips("172.67.177.176", "104.21.40.59"),
        "shirodoujin.com" to ips("172.67.193.133", "104.21.65.224"),
        "mkissa.to" to ips("172.67.187.90", "104.21.56.175"),
        "api.mkissa.net" to ips("104.21.16.1", "104.21.32.1"),
        "cdn.mkissa.net" to ips("104.21.16.1", "104.21.32.1"),
        "doujinku.org" to ips("104.21.75.106", "172.67.221.88"),
        "komikdewasa.art" to ips("104.21.16.1", "104.21.32.1"),
        "komikdewasa.mom" to ips("104.21.65.164", "172.67.164.237"),
        "www.komikdewasa.mom" to ips("104.21.65.164", "172.67.164.237"),
        "warungkomikcdn.icu" to ips("104.21.67.240", "172.67.182.250"),
        "warungkomik.icu" to ips("104.21.57.67", "172.67.189.98"),
        "wp.youtube-anime.com" to ips("104.21.86.174", "172.67.223.73"),
        "ytimgf.youtube-anime.com" to ips("104.21.86.174", "172.67.223.73"),
        "s4.anilist.co" to ips("104.26.14.71", "104.26.15.71", "172.67.71.232"),
        "cdn.myanimelist.net" to ips("23.219.205.59", "23.219.205.75"),
        "cdn.mangaupdates.com" to ips("24.199.69.189"),
        "thumb.mghcdn.com" to ips("104.26.12.244", "104.26.13.244", "172.67.72.150"),
        "komiku.org" to KOMIKU_IPS,
        "api.komiku.org" to KOMIKU_IPS,
        "komiku.to" to KOMIKU_IMAGE_IPS,
        "thumbnail.komiku.to" to KOMIKU_IMAGE_IPS,
        "img.mangaku.top" to ips("104.21.76.157", "172.67.197.45"),
        "update.komikid.org" to ips("104.21.34.115", "172.67.160.123"),
        "komikindo.ch" to ips("104.21.49.106", "172.67.189.191"),
        "komikindo.click" to ips("104.21.87.133", "172.67.143.97"),
        "komikindo.sh" to ips("104.21.48.151", "172.67.153.90"),
        "komikindo.blog" to ips("104.21.16.1", "104.21.32.1"),
        "v7.kiryuu.to" to KIRYUU_IPS,
        "v8.kiryuu.to" to KIRYUU_IPS,
        "cdn.kiryuu.io" to ips("104.21.63.24", "172.67.169.62"),
        "i.88cdn.cloud" to ips("104.21.26.203", "172.67.168.135"),
        "bacakomik.my" to ips("104.21.32.127", "172.67.151.249"),
        "bacakomik.cx" to ips("104.21.50.243", "172.67.215.3"),
        "bacakomik.pics" to ips("104.21.69.191", "172.67.212.52"),
        "komikcdn.me" to ips("104.21.17.74", "172.67.223.60"),
        "10.ikiru.wtf" to IKIRU_WTF_IPS,
        "ikiru.wtf" to IKIRU_WTF_IPS,
        "v1.ikiru.wtf" to IKIRU_WTF_IPS,
        "ikiru.ws" to IKIRU_WS_IPS,
        "v1.ikiru.ws" to IKIRU_WS_IPS,
        "ikiru.app" to IKIRU_APP_IPS,
        "cdn.ikiru.app" to IKIRU_APP_IPS,
        "ikiru.id" to ips("104.21.59.105", "172.67.223.11"),
        "cdn.ikiru.id" to ips("104.21.59.105", "172.67.223.11"),
        "i0.wp.com" to WP_COM_IPS,
        "i1.wp.com" to WP_COM_IPS,
        "i2.wp.com" to WP_COM_IPS,
        "i3.wp.com" to WP_COM_IPS,
        "i4.wp.com" to WP_COM_4_IPS
    )

    private fun staticIpsFor(hostname: String): List<InetAddress> {
        STATIC_HOSTS[hostname]?.let { return it }
        if (hostname == "linksaya.com" || hostname.endsWith(".linksaya.com")) {
            return LINKSAYA_IPS
        }
        return emptyList()
    }

    private val BLOCKED_IPS = setOf("202.3.218.139", "180.131.144.144", "180.131.144.145", "36.86.63.181", "36.86.63.182")
    // Indonesian ISP DNS filtering (Internet Positif) rotates within these ranges,
    // so match the whole prefix rather than a few exact addresses.
    private val BLOCKED_IP_PREFIXES = listOf("202.3.218.", "180.131.144.", "36.86.63.")
    private const val DNS_CACHE_TTL_MS = 10 * 60 * 1000L
    private const val DNS_FALLBACK_CACHE_TTL_MS = 60 * 1000L

    private data class DnsCacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val dnsCache = ConcurrentHashMap<String, DnsCacheEntry>()
    private val dnsLocks = ConcurrentHashMap<String, Any>()

    private fun isBlockedAddress(ip: InetAddress): Boolean {
        val addr = ip.hostAddress ?: return true
        if (ip.isLoopbackAddress || ip.isAnyLocalAddress || ip.isLinkLocalAddress ||
            ip.isSiteLocalAddress || ip.isMulticastAddress
        ) {
            return true
        }
        return addr in BLOCKED_IPS || BLOCKED_IP_PREFIXES.any { addr.startsWith(it) }
    }

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    private fun lookupDohOnce(url: String): List<InetAddress> {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .build()
            dohClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val json = JSONObject(resp.body.string())
                val answers = json.optJSONArray("Answer") ?: return emptyList()
                buildList {
                    for (i in 0 until answers.length()) {
                        val obj = answers.optJSONObject(i) ?: continue
                        if (obj.optInt("type") == 1) {
                            val data = obj.optString("data")
                            if (data.isNotBlank()) {
                                runCatching { InetAddress.getByName(data) }.getOrNull()?.let(::add)
                            }
                        }
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun lookupDoh(hostname: String): List<InetAddress> {
        // Query literal-IP DoH endpoints so a poisoned system resolver cannot affect them.
        val urls = listOf(
            "https://1.1.1.1/dns-query?name=$hostname&type=A",
            "https://8.8.8.8/resolve?name=$hostname&type=A"
        )
        for (url in urls) {
            val addresses = lookupDohOnce(url)
            if (addresses.isNotEmpty()) return addresses
        }
        return emptyList()
    }

    /**
     * Prefer fresh system/DoH answers, and only use the static host map as a fallback when
     * both are unavailable. This keeps stale pinned addresses from overriding current DNS.
     */
    internal fun mergeResolvedAddresses(
        hostname: String,
        rawSystem: List<InetAddress>,
        dohAddresses: List<InetAddress>
    ): List<InetAddress> {
        val fresh = (rawSystem + dohAddresses)
            .filterNot(::isBlockedAddress)
            .distinctBy { it.hostAddress }
        if (fresh.isNotEmpty()) return fresh

        val staticFallback = staticIpsFor(hostname.lowercase())
            .filterNot(::isBlockedAddress)
            .distinctBy { it.hostAddress }
        if (staticFallback.isNotEmpty()) return staticFallback

        return rawSystem
    }

    val customDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val lower = hostname.lowercase()
            val now = System.currentTimeMillis()
            dnsCache[lower]?.let { entry ->
                if (entry.expiresAtMs > now) return entry.addresses
                dnsCache.remove(lower, entry)
            }

            val lock = dnsLocks.getOrPut(lower) { Any() }
            synchronized(lock) {
                dnsCache[lower]?.let { entry ->
                    if (entry.expiresAtMs > System.currentTimeMillis()) return entry.addresses
                    dnsCache.remove(lower, entry)
                }

                val rawSystem = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull().orEmpty()
                val cleanSystem = rawSystem.filterNot(::isBlockedAddress)
                val wasBlocked = rawSystem.isNotEmpty() && cleanSystem.size < rawSystem.size
                val staticIps = staticIpsFor(lower).filterNot(::isBlockedAddress)

                val shouldTryDoh = wasBlocked ||
                    (cleanSystem.isEmpty() && (staticIps.isEmpty() || rawSystem.isEmpty()))
                val dohIps = if (shouldTryDoh) lookupDoh(hostname) else emptyList()

                val resolved = mergeResolvedAddresses(lower, rawSystem, dohIps)
                if (resolved.isNotEmpty()) {
                    val ttl = if (resolved.any { !isBlockedAddress(it) }) {
                        DNS_CACHE_TTL_MS
                    } else {
                        DNS_FALLBACK_CACHE_TTL_MS
                    }
                    dnsCache[lower] = DnsCacheEntry(resolved, System.currentTimeMillis() + ttl)
                    return resolved
                }

                return rawSystem
            }
        }
    }

    val defaultHeadersInterceptor = Interceptor { chain ->
        val req = chain.request()
        val host = req.url.host
        val builder = req.newBuilder()
        if (req.header("User-Agent").isNullOrBlank()) {
            builder.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
        }

        if (req.header("Referer").isNullOrBlank()) {
            if (host.contains("mangapill") || host.contains("readdetectiveconan") || host.contains("mangap")) {
                builder.header("Referer", "https://mangapill.com/")
            } else if (host.contains("weebcentral") || host.contains("lastation") || host.contains("planeptune") || host.contains("compsci88")) {
                builder.header("Referer", "https://weebcentral.com/")
            } else if (host.contains("manhwatop")) {
                builder.header("Referer", "https://manhwatop.com/")
            } else if (host.contains("mangadex")) {
                builder.header("Referer", "https://mangadex.org/")
            } else if (host.contains("dojing")) {
                builder.header("Referer", "https://dojing.net/")
            } else if (host.contains("shirodoujin")) {
                builder.header("Referer", "https://shirodoujin.com/")
            } else if (host.contains("doujinku")) {
                builder.header("Referer", "https://doujinku.org/")
            } else if (host.contains("komikdewasa.mom") || host.contains("linksaya")) {
                builder.header("Referer", "https://komikdewasa.mom/")
            } else if (host.contains("komikdewasa") || host.contains("warungkomik")) {
                builder.header("Referer", "https://komikdewasa.art/")
            } else if (host.contains("mkissa") || host.contains("youtube-anime")) {
                builder.header("Referer", "https://mkissa.to/")
            } else if (host.contains("komikindo")) {
                builder.header("Referer", "https://komikindo.sh/")
            } else if (host.contains("komiku") || host.contains("mangaku.top") || host.contains("komikid.org")) {
                builder.header("Referer", "https://komiku.org/")
            } else if (host.contains("kiryuu")) {
                builder.header("Referer", "https://v8.kiryuu.to/")
            } else if (host.contains("ikiru")) {
                builder.header("Referer", "https://v1.ikiru.ws/")
            } else if (host.contains("bacakomik")) {
                builder.header("Referer", "https://bacakomik.cx/")
            }
        }
        chain.proceed(builder.build())
    }

    private val HTTPS_UPGRADE_DOMAINS = listOf(
        "linksaya.com",
        "komikdewasa.mom",
        "komikdewasa.art",
        "wp.com",
        "komiku.org",
        "komiku.to",
        "mangaku.top",
        "komikid.org",
        "komikindo.sh",
        "komikindo.click",
        "komikindo.blog",
        "komikindo.ch",
        "kiryuu.to",
        "kiryuu.io",
        "ikiru.app",
        "ikiru.ws",
        "ikiru.wtf",
        "bacakomik.cx",
        "bacakomik.my",
        "bacakomik.pics",
        "88cdn.cloud",
        "komikcdn.me"
    )

    private fun isHttpsUpgradeHost(host: String): Boolean =
        HTTPS_UPGRADE_DOMAINS.any { host == it || host.endsWith(".$it") }

    fun normalizeImageUrl(url: String): String {
        val trimmed = url.trim()
        val normalized = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
        if (!normalized.startsWith("http://", ignoreCase = true)) return normalized
        val host = normalized.toHttpUrlOrNull()?.host?.lowercase() ?: return normalized
        return if (isHttpsUpgradeHost(host)) {
            "https://" + normalized.substring("http://".length)
        } else {
            normalized
        }
    }

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .dns(customDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(defaultHeadersInterceptor)
        .build()
}
