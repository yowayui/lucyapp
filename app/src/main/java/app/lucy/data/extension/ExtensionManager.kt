package app.lucy.data.extension

import android.content.Context
import android.content.pm.PackageManager
import android.util.JsonReader
import android.util.JsonToken
import androidx.compose.runtime.Immutable
import app.lucy.data.source.NetworkClient
import dalvik.system.PathClassLoader
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class ExtensionMeta(
    val name: String,
    val pkg: String,
    val apkUrl: String,
    val version: String,
    val lang: String,
    val isInstalled: Boolean = false,
    val sources: List<String> = emptyList(),
    val nameLower: String = name.lowercase(),
    val versionLabel: String = "v$version • [${lang.uppercase()}]",
    val sourcesLabel: String = if (sources.isEmpty()) "" else {
        "Sources: " + sources.take(3).joinToString() + if (sources.size > 3) " +${sources.size - 3}" else ""
    },
    val searchText: String = buildString {
        append(name).append(' ').append(pkg).append(' ').append(lang)
        for (s in sources) append(' ').append(s)
    }.lowercase()
)

object ExtensionManager {

    private const val INDEX_URL = "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.json"

    // Default curated list so user can test offline or instantly without network wait
    val CURATED_EXTENSIONS = listOf(
        ExtensionMeta(
            name = "Komiku",
            pkg = "eu.kanade.tachiyomi.extension.id.komiku",
            apkUrl = "https://github.com/keiyoushi/extensions/releases/download/b4f9106-2/tachiyomi-id.komiku-v1.6.4.apk",
            version = "1.6.4",
            lang = "id",
            sources = listOf("Komiku")
        ),
        ExtensionMeta(
            name = "Kiryuu",
            pkg = "eu.kanade.tachiyomi.extension.id.kiryuu",
            apkUrl = "https://github.com/keiyoushi/extensions/releases/download/b4f9106-2/tachiyomi-id.kiryuu-v1.6.61.apk",
            version = "1.6.61",
            lang = "id",
            sources = listOf("Kiryuu")
        ),
        ExtensionMeta(
            name = "BacaKomik",
            pkg = "eu.kanade.tachiyomi.extension.id.bacakomik",
            apkUrl = "https://github.com/keiyoushi/extensions/releases/download/8d597e1/tachiyomi-id.bacakomik-v1.6.5.apk",
            version = "1.6.5",
            lang = "id",
            sources = listOf("BacaKomik")
        ),
        ExtensionMeta(
            name = "MangaPill",
            pkg = "eu.kanade.tachiyomi.extension.en.mangapill",
            apkUrl = "https://github.com/keiyoushi/extensions/releases/download/b4f9106-1/tachiyomi-en.mangapill-v1.6.1.apk",
            version = "1.6.1",
            lang = "en",
            sources = listOf("MangaPill")
        ),
        ExtensionMeta(
            name = "MangaDex",
            pkg = "eu.kanade.tachiyomi.extension.all.mangadex",
            apkUrl = "https://github.com/keiyoushi/extensions/releases/download/b4f9106-0/tachiyomi-all.mangadex-v1.6.5.apk",
            version = "1.6.5",
            lang = "all",
            sources = listOf("MangaDex")
        )
    )

    private val loadedSources = ConcurrentHashMap<String, List<CatalogueSource>>()
    private val loadedByApkName = ConcurrentHashMap<String, List<CatalogueSource>>()
    @Volatile
    private var cachedIndexExtensions: List<ExtensionMeta>? = null

    fun extSeriesSlug(sourceId: Long, mangaUrl: String): String = "ext|$sourceId|$mangaUrl"

    fun parseExtSeriesSlug(slug: String): Pair<Long, String>? {
        if (!slug.startsWith("ext|")) return null
        val rest = slug.removePrefix("ext|")
        val sep = rest.indexOf('|')
        if (sep <= 0) return null
        val sourceId = rest.take(sep).toLongOrNull() ?: return null
        val mangaUrl = rest.substring(sep + 1)
        if (mangaUrl.isBlank()) return null
        return sourceId to mangaUrl
    }

    suspend fun findSourceById(context: Context, sourceId: Long): CatalogueSource? {
        getLoadedSources().firstOrNull { it.id == sourceId }?.let { return it }
        return loadAllInstalled(context).firstOrNull { it.id == sourceId }
    }

    fun getExtensionsDir(context: Context): File {
        val dir = File(context.filesDir, "exts")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun isInstalled(context: Context, pkg: String): Boolean {
        val file = File(getExtensionsDir(context), "$pkg.apk")
        return file.exists() && file.length() > 0
    }

    fun getCachedExtensions(context: Context): List<ExtensionMeta>? {
        val cached = cachedIndexExtensions ?: return null
        val dir = File(context.filesDir, "exts")
        val installedSet = dir.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".apk") }
            ?.map { it.name.removeSuffix(".apk") }
            ?.toHashSet()
            ?: emptySet()
        return mergeAndSortExtensions(cached, installedSet)
    }

    private fun mergeAndSortExtensions(
        base: List<ExtensionMeta>,
        installedSet: Set<String>
    ): List<ExtensionMeta> {
        val result = ArrayList<ExtensionMeta>(base.size + installedSet.size)
        val presentPkgs = HashSet<String>(base.size * 2)
        for (ext in base) {
            presentPkgs.add(ext.pkg)
            val installed = ext.pkg in installedSet
            result.add(if (ext.isInstalled == installed) ext else ext.copy(isInstalled = installed))
        }
        for (installedPkg in installedSet) {
            if (installedPkg !in presentPkgs) {
                val simpleName = installedPkg.substringAfterLast(".").replaceFirstChar { it.uppercase() }
                result.add(
                    ExtensionMeta(
                        name = simpleName,
                        pkg = installedPkg,
                        apkUrl = "",
                        version = "Installed",
                        lang = "all",
                        isInstalled = true,
                        sources = listOf(simpleName)
                    )
                )
            }
        }
        result.sortWith(
            compareByDescending<ExtensionMeta> { it.isInstalled }
                .thenBy { it.nameLower }
        )
        return result
    }

    suspend fun fetchAvailableExtensions(
        context: Context,
        forceRefresh: Boolean = false
    ): List<ExtensionMeta> = withContext(Dispatchers.IO) {
        val installedSet = getExtensionsDir(context).listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".apk") }
            ?.map { it.name.removeSuffix(".apk") }
            ?.toHashSet()
            ?: emptySet()

        val cached = if (!forceRefresh) cachedIndexExtensions else null
        val baseList = if (cached != null) {
            cached
        } else {
            val parsed = runCatching {
                val req = Request.Builder().url(INDEX_URL).build()
                NetworkClient.okHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body ?: return@use emptyList()
                    JsonReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                        parseExtensionsIndex(reader)
                    }
                }
            }.getOrDefault(emptyList())

            if (parsed.isNotEmpty()) {
                cachedIndexExtensions = parsed
                parsed
            } else {
                CURATED_EXTENSIONS
            }
        }

        mergeAndSortExtensions(baseList, installedSet)
    }

    // Streaming parser avoids loading ~1MB string + thousands of JSONObject maps into heap
    private fun parseExtensionsIndex(reader: JsonReader): List<ExtensionMeta> {
        val result = ArrayList<ExtensionMeta>(1800)
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "extensionList" -> {
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            if (reader.nextName() == "extensions" && reader.peek() == JsonToken.BEGIN_ARRAY) {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    parseExtensionEntry(reader)?.let(result::add)
                                }
                                reader.endArray()
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else {
                        reader.skipValue()
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return result
    }

    private fun parseExtensionEntry(reader: JsonReader): ExtensionMeta? {
        var name = ""
        var pkg = ""
        var ver = ""
        var apkUrl = ""
        var lang = "all"
        val sources = mutableListOf<String>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "name" -> name = reader.nextStringOrEmpty()
                "packageName" -> pkg = reader.nextStringOrEmpty()
                "versionName" -> ver = reader.nextStringOrEmpty()
                "resources" -> {
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            if (reader.nextName() == "apkUrl") {
                                apkUrl = reader.nextStringOrEmpty()
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else {
                        reader.skipValue()
                    }
                }
                "sources" -> {
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    when (reader.nextName()) {
                                        "name" -> sources.add(reader.nextStringOrEmpty())
                                        "language" -> {
                                            val l = reader.nextStringOrEmpty()
                                            if (l.isNotBlank()) lang = l
                                        }
                                        else -> reader.skipValue()
                                    }
                                }
                                reader.endObject()
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endArray()
                    } else {
                        reader.skipValue()
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (apkUrl.isBlank()) return null
        return ExtensionMeta(
            name = name,
            pkg = pkg,
            apkUrl = apkUrl,
            version = ver,
            lang = lang,
            isInstalled = false,
            sources = sources
        )
    }

    private fun JsonReader.nextStringOrEmpty(): String {
        return if (peek() == JsonToken.NULL) {
            nextNull()
            ""
        } else {
            nextString()
        }
    }

    suspend fun installExtension(
        context: Context,
        meta: ExtensionMeta,
        onProgress: (Int) -> Unit = {}
    ): Result<List<CatalogueSource>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = getExtensionsDir(context)
            val targetFile = File(dir, "${meta.pkg}.apk")
            val tempFile = File(dir, "${meta.pkg}.tmp")

            if (tempFile.exists()) tempFile.delete()

            val req = Request.Builder().url(meta.apkUrl).build()
            val resp = NetworkClient.okHttp.newCall(req).execute()
            resp.use { r ->
                if (!r.isSuccessful) {
                    error("Failed to download APK: HTTP ${r.code}")
                }

                val body = r.body ?: error("Empty response body")
                val totalBytes = body.contentLength()
                var lastPercent = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var read: Int
                        var totalRead = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            totalRead += read
                            if (totalBytes > 0) {
                                val percent = (100 * totalRead / totalBytes).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                error("Failed to rename temporary APK to target file")
            }

            // Android 14+ requires dynamically loaded dex files to be read-only
            targetFile.setReadOnly()

            // Load and instantiate sources
            loadSourcesFromApk(context, targetFile)
        }
    }

    fun uninstallExtension(context: Context, pkg: String): Boolean {
        loadedSources.remove(pkg)
        loadedByApkName.remove("$pkg.apk")
        val file = File(getExtensionsDir(context), "$pkg.apk")
        return if (file.exists()) file.delete() else true
    }

    fun getLoadedSources(): List<CatalogueSource> {
        return loadedSources.values.flatten()
    }

    suspend fun loadExtensionSources(context: Context, pkg: String): List<CatalogueSource> =
        withContext(Dispatchers.IO) {
            loadedSources[pkg]?.let { return@withContext it }
            val apkName = "$pkg.apk"
            loadedByApkName[apkName]?.let { return@withContext it }
            val apkFile = File(getExtensionsDir(context), apkName)
            if (!apkFile.exists() || apkFile.length() <= 0L) return@withContext emptyList()
            if (apkFile.canWrite()) apkFile.setReadOnly()
            loadSourcesFromApk(context, apkFile)
        }

    suspend fun loadAllInstalled(context: Context): List<CatalogueSource> = withContext(Dispatchers.IO) {
        val dir = getExtensionsDir(context)
        val apkFiles = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") } ?: emptyList()
        val all = mutableListOf<CatalogueSource>()
        for (apk in apkFiles) {
            val cached = loadedByApkName[apk.name]
            if (cached != null) {
                all.addAll(cached)
                continue
            }
            runCatching {
                if (apk.canWrite()) apk.setReadOnly()
                val sources = loadSourcesFromApk(context, apk)
                all.addAll(sources)
            }
        }
        all
    }

    @Suppress("DEPRECATION")
    private fun loadSourcesFromApk(context: Context, apkFile: File): List<CatalogueSource> {
        val pkgManager = context.packageManager
        val pkgInfo = pkgManager.getPackageArchiveInfo(
            apkFile.absolutePath,
            PackageManager.GET_META_DATA
        ) ?: error("Failed to parse APK archive info: ${apkFile.name}")

        val metaData = pkgInfo.applicationInfo?.metaData
            ?: error("No meta-data found in ${apkFile.name}")

        val classLoader = PathClassLoader(apkFile.absolutePath, null, context.classLoader)

        val classNames = (metaData.getString("tachiyomi.extension.class")
            ?: metaData.getString("tachiyomi.extension.factory")).orEmpty()

        if (classNames.isBlank()) {
            error("No tachiyomi.extension.class or factory found in ${apkFile.name}")
        }

        val catalogueSources = mutableListOf<CatalogueSource>()

        for (rawClass in classNames.split(";")) {
            val className = rawClass.trim().let {
                if (it.startsWith(".")) pkgInfo.packageName + it else it
            }
            if (className.isBlank()) continue

            val clazz = Class.forName(className, false, classLoader)
            val instance = clazz.getDeclaredConstructor().newInstance()

            val rawSources: List<Source> = when (instance) {
                is Source -> listOf(instance)
                is SourceFactory -> instance.createSources()
                else -> emptyList()
            }

            for (s in rawSources) {
                if (s is CatalogueSource) {
                    catalogueSources.add(s)
                }
            }
        }

        loadedSources[pkgInfo.packageName] = catalogueSources
        loadedByApkName[apkFile.name] = catalogueSources
        return catalogueSources
    }
}
