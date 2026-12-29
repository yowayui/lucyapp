package app.lucy

import app.lucy.data.extension.ExtensionManager
import app.lucy.data.extension.ExtensionMeta
import app.lucy.data.source.NetworkClient
import app.lucy.ui.screens.resolveChapterFromList
import eu.kanade.tachiyomi.network.inferChromeUserAgent
import eu.kanade.tachiyomi.network.interceptor.CloudflareChallengeDetector
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import okhttp3.Headers
import org.junit.Test
import java.net.InetAddress

class ExtensionManagerCheck {
    @Test
    fun verifySourceModelsContract() {
        val manga = SManga.create().apply {
            url = "/manga/one-piece"
            title = "One Piece"
            genre = "Action, Adventure, Comedy"
            status = SManga.ONGOING
            update_strategy = UpdateStrategy.ALWAYS_UPDATE
        }
        check(manga.title == "One Piece") { "Title mismatch" }
        check(manga.getGenres() == listOf("Action", "Adventure", "Comedy")) { "Genre parsing mismatch" }

        val copy = manga.copy()
        check(copy.title == manga.title && copy.url == manga.url) { "Manga copy contract failed" }

        val chapter = SChapter.create().apply {
            url = "/manga/one-piece/chapter-1"
            name = "Chapter 1"
            chapter_number = 1.0f
        }
        check(chapter.chapter_number == 1.0f) { "Chapter number mismatch" }

        val page = Page(index = 0, url = "https://example.com/page1", imageUrl = "https://example.com/page1.jpg")
        check(page.number == 1) { "Page number 1-based indexing failed" }

        val mangasPage = MangasPage(listOf(manga), false)
        val (mangas, hasNext) = mangasPage
        check(mangas.size == 1 && !hasNext) { "MangasPage destructuring failed" }

        val filterList = FilterList()
        check(filterList.isEmpty()) { "Empty FilterList check failed" }
    }

    @Test
    fun verifyExtSlugRoundTrip() {
        val slug = ExtensionManager.extSeriesSlug(123456789L, "/manga/solo|leveling")
        val parsed = ExtensionManager.parseExtSeriesSlug(slug)
        check(parsed == (123456789L to "/manga/solo|leveling")) { "Slug round-trip failed: $parsed" }
        check(ExtensionManager.parseExtSeriesSlug("regular-slug") == null) { "Non-ext slug should return null" }
    }

    @Test
    fun verifyNormalizeImageUrl() {
        check(NetworkClient.normalizeImageUrl("http://img6.linksaya.com/page/1.jpg") == "https://img6.linksaya.com/page/1.jpg")
        check(NetworkClient.normalizeImageUrl("https://img6.linksaya.com/page/1.jpg") == "https://img6.linksaya.com/page/1.jpg")
        check(NetworkClient.normalizeImageUrl("http://i1.wp.com/page/1.jpg") == "https://i1.wp.com/page/1.jpg")
        check(NetworkClient.normalizeImageUrl("http://img.mangaku.top/page/1.jpg") == "https://img.mangaku.top/page/1.jpg")
        check(NetworkClient.normalizeImageUrl("http://cdn.kiryuu.io/page/1.jpg") == "https://cdn.kiryuu.io/page/1.jpg")
        check(NetworkClient.normalizeImageUrl("http://cdn.ikiru.app/page/1.avif") == "https://cdn.ikiru.app/page/1.avif")
        check(NetworkClient.normalizeImageUrl("//thumbnail.komiku.to/page/1.jpg") == "https://thumbnail.komiku.to/page/1.jpg")
        check(NetworkClient.normalizeImageUrl("http://example.com/page/1.jpg") == "http://example.com/page/1.jpg")
    }

    @Test
    fun verifyFreshDnsWinsOverStaleStaticPins() {
        val fresh = InetAddress.getByName("104.21.30.62")
        val stale = InetAddress.getByName("103.42.245.164")
        val selected = NetworkClient.mergeResolvedAddresses(
            hostname = "thumbnail.komiku.to",
            rawSystem = listOf(fresh),
            dohAddresses = emptyList()
        ).mapNotNull { it.hostAddress }
        check(fresh.hostAddress.orEmpty() in selected) { "Missing fresh system address: $selected" }
        check(stale.hostAddress.orEmpty() !in selected) { "Stale static address leaked: $selected" }
    }

    @Test
    fun verifyBlockedDnsUsesCleanDohAnswers() {
        val blocked = InetAddress.getByName("202.3.218.137")
        val doh = InetAddress.getByName("172.67.216.21")
        val selected = NetworkClient.mergeResolvedAddresses(
            hostname = "v7.kiryuu.to",
            rawSystem = listOf(blocked),
            dohAddresses = listOf(doh)
        ).mapNotNull { it.hostAddress }
        check(selected == listOf("172.67.216.21")) { "Expected clean DoH address only: $selected" }
    }

    @Test
    fun verifyCurrentSourceHostsHaveStaticFallbackIps() {
        val expected = mapOf(
            "thumbnail.komiku.to" to listOf("104.21.30.62", "172.67.172.50"),
            "img.mangaku.top" to listOf("104.21.76.157", "172.67.197.45"),
            "komikindo.sh" to listOf("104.21.48.151", "172.67.153.90"),
            "v8.kiryuu.to" to listOf("104.21.69.249", "172.67.216.21"),
            "cdn.kiryuu.io" to listOf("104.21.63.24", "172.67.169.62"),
            "v1.ikiru.wtf" to listOf("104.21.48.71", "172.67.181.50"),
            "v1.ikiru.ws" to listOf("104.21.14.12", "172.67.133.188"),
            "cdn.ikiru.app" to listOf("104.21.16.206", "172.67.215.235"),
            "bacakomik.cx" to listOf("104.21.50.243", "172.67.215.3"),
            "img6.linksaya.com" to listOf("104.21.5.134", "172.67.133.125")
        )
        for ((host, ips) in expected) {
            val selected = NetworkClient.mergeResolvedAddresses(host, emptyList(), emptyList())
                .mapNotNull { it.hostAddress }
            check(selected.containsAll(ips)) { "Missing static fallback IPs for $host: $selected" }
            check(selected.none { it == "103.42.245.164" }) { "Dead thumbnail IP still present: $selected" }
        }
    }

    @Test
    fun verifyResolveChapterFromList() {
        val fresh1 = SChapter.create().apply { url = "/new-1"; name = "Chapter 1"; chapter_number = 1f }
        val fresh2 = SChapter.create().apply { url = "/new-2"; name = "Chapter 2"; chapter_number = 2f }
        val chapters = listOf(fresh1, fresh2)

        val byUrl = SChapter.create().apply { url = "/new-2"; name = "Old Title" }
        check(resolveChapterFromList(chapters, byUrl) === fresh2) { "Expected exact URL match" }

        val byNameAfterUrlRotation = SChapter.create().apply { url = "/stale-1"; name = "Chapter 1" }
        check(resolveChapterFromList(chapters, byNameAfterUrlRotation) === fresh1) { "Expected name fallback after URL rotation" }
    }

    @Test
    fun verifyInferredChromeUserAgentRemovesWebViewMarkers() {
        val raw = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/AP2A.240905.003; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/124.0.6367.82 Mobile Safari/537.36"
        val inferred = inferChromeUserAgent(raw)
        check("; wv" !in inferred) { "WebView marker leaked: $inferred" }
        check("Version/" !in inferred) { "Version marker leaked: $inferred" }
        check(inferred.contains("Chrome/124.0.6367.82")) { "Chrome version lost: $inferred" }
        check(inferred.startsWith("Mozilla/5.0 (Linux; Android 10; K)")) { "Android clause not normalized: $inferred" }
        check(inferChromeUserAgent(null).contains("Chrome/")) { "Fallback UA missing Chrome" }
    }

    @Test
    fun verifyCloudflareChallengeDetection() {
        val cfHeaders = Headers.Builder()
            .add("Server", "cloudflare")
            .add("Content-Type", "text/html; charset=UTF-8")
            .build()
        check(
            CloudflareChallengeDetector.isChallenge(
                403,
                Headers.Builder().add("cf-mitigated", "challenge").build(),
                null,
            )
        ) { "cf-mitigated challenge must be detected" }
        check(
            CloudflareChallengeDetector.isChallenge(403, cfHeaders, "<title>Just a moment...</title>")
        ) { "HTML challenge body must be detected" }
        check(
            !CloudflareChallengeDetector.isChallenge(
                403,
                Headers.Builder()
                    .add("Server", "cloudflare")
                    .add("Content-Type", "application/json")
                    .build(),
                """{"error":"forbidden"}""",
            )
        ) { "JSON 403 should not be treated as a challenge" }
        check(
            !CloudflareChallengeDetector.isChallenge(
                200,
                Headers.Builder().add("Server", "cloudflare").build(),
                "Just a moment",
            )
        ) { "Successful responses must not be intercepted" }
    }

    @Test
    fun verifyExtensionVersionComparison() {
        check(ExtensionManager.isVersionNewer("1.6.35", "1.6.34")) { "Expected newer patch version" }
        check(ExtensionManager.isVersionNewer("1.7.0", "1.6.99")) { "Expected newer minor version" }
        check(!ExtensionManager.isVersionNewer("1.6.35", "1.6.35")) { "Same version is not newer" }
        check(!ExtensionManager.isVersionNewer("1.6.34", "1.6.35")) { "Older version is not newer" }
        check(!ExtensionManager.isVersionNewer("1.6.35", null)) { "Unknown installed version is not newer" }
        val updatedMeta = ExtensionMeta(
            name = "Example",
            pkg = "example.pkg",
            apkUrl = "https://example.invalid/ext.apk",
            version = "1.6.35",
            lang = "en",
        ).copy(isInstalled = true, installedVersion = "1.6.34", hasUpdate = true)
        check(updatedMeta.versionLabel.contains("installed v1.6.34")) {
            "Update label should reflect copied state: ${updatedMeta.versionLabel}"
        }
    }
}
