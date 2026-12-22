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
    private val LINKSAYA_IPS = listOf(
        InetAddress.getByName("104.21.5.134"),
        InetAddress.getByName("172.67.133.125")
    )
    private val WP_COM_IPS = listOf(InetAddress.getByName("192.0.77.2"))

    private val STATIC_HOSTS = mapOf(
        "mangapill.com" to listOf(InetAddress.getByName("104.21.5.54"), InetAddress.getByName("172.67.133.1")),
        "cdn.readdetectiveconan.com" to listOf(InetAddress.getByName("104.21.64.158"), InetAddress.getByName("172.67.186.172")),
        "weebcentral.com" to listOf(InetAddress.getByName("104.21.32.126"), InetAddress.getByName("172.67.151.248")),
        "scans.lastation.us" to listOf(InetAddress.getByName("104.21.94.250"), InetAddress.getByName("172.67.142.40")),
        "hot.planeptune.us" to listOf(InetAddress.getByName("172.67.198.66"), InetAddress.getByName("104.21.36.180")),
        "temp.compsci88.com" to listOf(InetAddress.getByName("172.67.183.54"), InetAddress.getByName("104.21.51.175")),
        "manhwatop.com" to listOf(InetAddress.getByName("172.67.202.193"), InetAddress.getByName("104.21.77.2")),
        "c1.manhwatop.com" to listOf(InetAddress.getByName("172.67.202.193"), InetAddress.getByName("104.21.77.2")),
        "c2.manhwatop.com" to listOf(InetAddress.getByName("172.67.202.193"), InetAddress.getByName("104.21.77.2")),
        "c3.manhwatop.com" to listOf(InetAddress.getByName("172.67.202.193"), InetAddress.getByName("104.21.77.2")),
        "c4.manhwatop.com" to listOf(InetAddress.getByName("104.21.77.2"), InetAddress.getByName("172.67.202.193")),
        "c5.manhwatop.com" to listOf(InetAddress.getByName("172.67.202.193"), InetAddress.getByName("104.21.77.2")),
        "api.mangadex.org" to listOf(InetAddress.getByName("45.129.229.1")),
        "uploads.mangadex.org" to listOf(InetAddress.getByName("45.129.229.2")),
        "dojing.net" to listOf(InetAddress.getByName("172.67.177.176"), InetAddress.getByName("104.21.40.59")),
        "shirodoujin.com" to listOf(InetAddress.getByName("172.67.193.133"), InetAddress.getByName("104.21.65.224")),
        "mkissa.to" to listOf(InetAddress.getByName("172.67.187.90"), InetAddress.getByName("104.21.56.175")),
        "api.mkissa.net" to listOf(InetAddress.getByName("172.67.187.90"), InetAddress.getByName("104.21.56.175")),
        "cdn.mkissa.net" to listOf(InetAddress.getByName("172.67.187.90"), InetAddress.getByName("104.21.56.175")),
        "doujinku.org" to listOf(InetAddress.getByName("104.21.75.106"), InetAddress.getByName("172.67.221.88")),
        "komikdewasa.art" to listOf(InetAddress.getByName("104.21.76.105"), InetAddress.getByName("172.67.193.15")),
        "komikdewasa.mom" to listOf(InetAddress.getByName("104.21.65.164"), InetAddress.getByName("172.67.164.237")),
        "www.komikdewasa.mom" to listOf(InetAddress.getByName("104.21.65.164"), InetAddress.getByName("172.67.164.237")),
        "warungkomikcdn.icu" to listOf(InetAddress.getByName("104.21.67.240"), InetAddress.getByName("172.67.182.250")),
        "warungkomik.icu" to listOf(InetAddress.getByName("104.21.67.240"), InetAddress.getByName("172.67.182.250")),
        "wp.youtube-anime.com" to listOf(InetAddress.getByName("104.21.86.174"), InetAddress.getByName("172.67.223.73")),
        "ytimgf.youtube-anime.com" to listOf(InetAddress.getByName("104.21.86.174"), InetAddress.getByName("172.67.223.73")),
        "s4.anilist.co" to listOf(InetAddress.getByName("104.26.14.71"), InetAddress.getByName("104.26.15.71"), InetAddress.getByName("172.67.71.232")),
        "cdn.myanimelist.net" to listOf(InetAddress.getByName("23.203.165.123"), InetAddress.getByName("23.203.165.128")),
        "cdn.mangaupdates.com" to listOf(InetAddress.getByName("209.38.117.245")),
        "thumb.mghcdn.com" to listOf(InetAddress.getByName("104.26.12.244"), InetAddress.getByName("104.26.13.244"), InetAddress.getByName("172.67.72.150")),
        "komiku.org" to listOf(InetAddress.getByName("104.21.40.71"), InetAddress.getByName("172.67.180.174")),
        "img.komiku.org" to listOf(InetAddress.getByName("104.21.40.71"), InetAddress.getByName("172.67.180.174")),
        "thumbnail.komiku.to" to listOf(InetAddress.getByName("103.42.245.164")),
        "komikindo.ch" to listOf(InetAddress.getByName("104.21.49.106"), InetAddress.getByName("172.67.189.191")),
        "v7.kiryuu.to" to listOf(InetAddress.getByName("104.21.69.249"), InetAddress.getByName("172.67.216.21")),
        "kiryuu.to" to listOf(InetAddress.getByName("104.21.69.249"), InetAddress.getByName("172.67.216.21")),
        "bacakomik.my" to listOf(InetAddress.getByName("104.21.32.127"), InetAddress.getByName("172.67.151.249")),
        "10.ikiru.wtf" to listOf(InetAddress.getByName("104.21.48.71"), InetAddress.getByName("172.67.181.50")),
        "ikiru.id" to listOf(InetAddress.getByName("104.21.59.105"), InetAddress.getByName("172.67.223.11")),
        "cdn.ikiru.id" to listOf(InetAddress.getByName("104.21.59.105"), InetAddress.getByName("172.67.223.11")),
        "i0.wp.com" to WP_COM_IPS,
        "i1.wp.com" to WP_COM_IPS,
        "i2.wp.com" to WP_COM_IPS,
        "i3.wp.com" to WP_COM_IPS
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
    private val dnsCache = ConcurrentHashMap<String, List<InetAddress>>()

    private fun isBlockedAddress(ip: InetAddress): Boolean {
        val addr = ip.hostAddress ?: return true
        if (ip.isLoopbackAddress || ip.isAnyLocalAddress || ip.isLinkLocalAddress) return true
        return addr in BLOCKED_IPS || BLOCKED_IP_PREFIXES.any { addr.startsWith(it) }
    }

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    private fun lookupDoh(hostname: String): List<InetAddress> {
        return runCatching {
            val req = Request.Builder()
                .url("https://1.1.1.1/dns-query?name=$hostname&type=A")
                .header("Accept", "application/dns-json")
                .build()
            dohClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val answers = json.optJSONArray("Answer") ?: return emptyList()
                buildList {
                    for (i in 0 until answers.length()) {
                        val obj = answers.optJSONObject(i) ?: continue
                        if (obj.optInt("type") == 1) {
                            val data = obj.optString("data")
                            if (data.isNotBlank()) add(InetAddress.getByName(data))
                        }
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    val customDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val lower = hostname.lowercase()
            dnsCache[lower]?.let { return it }

            val rawSystem = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull().orEmpty()
            val cleanSystem = rawSystem.filter { ip -> !isBlockedAddress(ip) }
            val wasBlocked = rawSystem.isNotEmpty() && cleanSystem.size < rawSystem.size

            val staticIps = staticIpsFor(lower)
            val dohIps = if (staticIps.isEmpty() && (wasBlocked || cleanSystem.isEmpty())) {
                lookupDoh(hostname)
            } else {
                emptyList()
            }

            val combined = (staticIps + dohIps + cleanSystem).distinctBy { it.hostAddress }
            if (combined.isNotEmpty()) {
                dnsCache[lower] = combined
                return combined
            }

            return rawSystem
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
            } else if (host.contains("komiku")) {
                builder.header("Referer", "https://komiku.org/")
            } else if (host.contains("komikindo")) {
                builder.header("Referer", "https://komikindo.ch/")
            } else if (host.contains("kiryuu")) {
                builder.header("Referer", "https://v7.kiryuu.to/")
            } else if (host.contains("ikiru")) {
                builder.header("Referer", "https://10.ikiru.wtf/")
            } else if (host.contains("bacakomik")) {
                builder.header("Referer", "https://bacakomik.my/")
            }
        }
        chain.proceed(builder.build())
    }

    fun normalizeImageUrl(url: String): String {
        if (!url.startsWith("http://", ignoreCase = true)) return url
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return url
        val httpsSupported = host == "linksaya.com" || host.endsWith(".linksaya.com") ||
            host == "komikdewasa.mom" || host.endsWith(".komikdewasa.mom") ||
            host == "wp.com" || host.endsWith(".wp.com")
        return if (httpsSupported) "https://" + url.substring("http://".length) else url
    }

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .dns(customDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(defaultHeadersInterceptor)
        .build()
}
