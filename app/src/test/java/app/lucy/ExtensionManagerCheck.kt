package app.lucy

import app.lucy.data.extension.ExtensionManager
import app.lucy.data.source.NetworkClient
import app.lucy.ui.screens.resolveChapterFromList
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import org.junit.Test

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
        check(NetworkClient.normalizeImageUrl("http://example.com/page/1.jpg") == "http://example.com/page/1.jpg")
    }

    @Test
    fun verifyBlockedHostsResolveToCloudflareIps() {
        val sourceHosts = NetworkClient.customDns.lookup("komikdewasa.mom").mapNotNull { it.hostAddress }
        check("104.21.65.164" in sourceHosts && "172.67.164.237" in sourceHosts) { "Missing static IPs: $sourceHosts" }
        check(sourceHosts.none { it.startsWith("202.3.218.") }) { "Blocked IP leaked: $sourceHosts" }

        val imageHosts = NetworkClient.customDns.lookup("img6.linksaya.com").mapNotNull { it.hostAddress }
        check("104.21.5.134" in imageHosts && "172.67.133.125" in imageHosts) { "Missing image CDN IPs: $imageHosts" }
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
}
