package app.lucy

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.lucy.data.extension.ExtensionManager
import eu.kanade.tachiyomi.network.JavaScriptEngine
import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExtensionRuntimeSmokeTest {

    @Test
    fun verifyQuickJsAndProtobufAndExtensions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        val jsResult: Int = JavaScriptEngine(context).evaluate("40 + 2")
        assertEquals(42, jsResult)
        assertTrue(ProtoBuf.Default.serializersModule != null)

        val extsDir = ExtensionManager.getExtensionsDir(context)
        val apks = extsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") }?.sortedBy { it.name }.orEmpty()
        Log.i("ExtSmokeTest", "Found ${apks.size} staged APKs")

        for (apk in apks) {
            val pkg = apk.name.removeSuffix(".apk")
            val sources = ExtensionManager.loadExtensionSources(context, pkg)
            assertTrue("No sources loaded from $pkg", sources.isNotEmpty())
            val src = sources.first()

            val listPage = runCatching {
                val pop = src.getPopularManga(1)
                if (pop.mangas.isNotEmpty()) pop else src.getLatestUpdates(1)
            }.getOrElse { t ->
                Log.e("ExtSmokeTest", "$pkg list error: ${t::class.java.name}: ${t.message}", t)
                if (t is LinkageError || t is ReflectiveOperationException || t is UninitializedPropertyAccessException) {
                    throw AssertionError("List linkage failure in $pkg (${src.name}): ${t::class.java.name}: ${t.message}", t)
                }
                null
            }

            Log.i("ExtSmokeTest", "$pkg (${src.name}): list=${listPage?.mangas?.size ?: -1}")

            if (listPage != null && listPage.mangas.isNotEmpty()) {
                val firstManga = listPage.mangas.first()
                val update = runCatching {
                    src.getMangaUpdate(firstManga, emptyList(), fetchDetails = true, fetchChapters = true)
                }.getOrElse { t ->
                    Log.e("ExtSmokeTest", "$pkg update error: ${t::class.java.name}: ${t.message}", t)
                    if (t is LinkageError || t is ReflectiveOperationException || t is UninitializedPropertyAccessException) {
                        throw AssertionError("getMangaUpdate linkage failure in $pkg (${src.name}): ${t::class.java.name}: ${t.message}", t)
                    }
                    null
                }
                Log.i("ExtSmokeTest", "$pkg (${src.name}): chapters=${update?.chapters?.size ?: -1}")
                if (update != null && update.chapters.isNotEmpty()) {
                    val firstChapter = update.chapters.first()
                    val pages = runCatching { src.getPageList(firstChapter) }.getOrElse { t ->
                        Log.e("ExtSmokeTest", "$pkg pages error: ${t::class.java.name}: ${t.message}", t)
                        if (t is LinkageError || t is ReflectiveOperationException || t is UninitializedPropertyAccessException) {
                            throw AssertionError("getPageList linkage failure in $pkg (${src.name}): ${t::class.java.name}: ${t.message}", t)
                        }
                        null
                    }
                    Log.i("ExtSmokeTest", "$pkg (${src.name}): pages=${pages?.size ?: -1}")
                }
            }

            runCatching { src.getSearchManga(1, "solo", FilterList()) }.getOrElse { t ->
                if (t is LinkageError || t is ReflectiveOperationException || t is UninitializedPropertyAccessException) {
                    throw AssertionError("getSearchManga linkage failure in $pkg (${src.name}): ${t::class.java.name}: ${t.message}", t)
                }
            }
        }
    }
}
