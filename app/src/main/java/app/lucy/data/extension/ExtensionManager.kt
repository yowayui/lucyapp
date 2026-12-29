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
    val installedVersion: String? = null,
    val hasUpdate: Boolean = false,
    val sources: List<String> = emptyList(),
    val nameLower: String = name.lowercase(),
    val sourcesLabel: String = if (sources.isEmpty()) "" else {
        "Sources: " + sources.take(3).joinToString() + if (sources.size > 3) " +${sources.size - 3}" else ""
    },
    val searchText: String = buildString {
        append(name).append(' ').append(pkg).append(' ').append(lang)
        for (s in sources) append(' ').append(s)
    }.lowercase()
) {
    val versionLabel: String
        get() = if (hasUpdate && !installedVersion.isNullOrBlank()) {
            "v$version • installed v$installedVersion • [${lang.uppercase()}]"
        } else {
            "v$version • [${lang.uppercase()}]"
        }
}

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
    private val sourcePackages = ConcurrentHashMap<Long, String>()
    private val installLocks = ConcurrentHashMap<String, Any>()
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
        val installedVersions = readInstalledVersions(context, installedSet)
        return mergeAndSortExtensions(cached, installedSet, installedVersions)
    }

    private fun readInstalledVersions(context: Context, installedSet: Set<String>): Map<String, String> {
        if (installedSet.isEmpty()) return emptyMap()
        val dir = getExtensionsDir(context)
        return installedSet.mapNotNull { pkg ->
            val file = File(dir, "$pkg.apk")
            if (!file.exists()) return@mapNotNull null
            val version = readApkVersion(context, file)
            if (version != null) pkg to version else null
        }.toMap()
    }

    private fun readApkVersion(context: Context, file: File): String? {
        return runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)?.versionName
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    internal fun isVersionNewer(latest: String?, installed: String?): Boolean {
        if (latest.isNullOrBlank() || installed.isNullOrBlank()) return false
        val latestParts = versionParts(latest)
        val installedParts = versionParts(installed)
        if (latestParts.isEmpty() || installedParts.isEmpty()) return false
        val size = maxOf(latestParts.size, installedParts.size)
        for (i in 0 until size) {
            val l = latestParts.getOrElse(i) { 0L }
            val cur = installedParts.getOrElse(i) { 0L }
            if (l != cur) return l > cur
        }
        return false
    }

    private fun versionParts(version: String): List<Long> {
        return Regex("""\d+""").findAll(version).mapNotNull { it.value.toLongOrNull() }.toList()
    }

    private fun mergeAndSortExtensions(
        base: List<ExtensionMeta>,
        installedSet: Set<String>,
        installedVersions: Map<String, String> = emptyMap()
    ): List<ExtensionMeta> {
        val result = ArrayList<ExtensionMeta>(base.size + installedSet.size)
        val presentPkgs = HashSet<String>(base.size * 2)
        for (ext in base) {
            presentPkgs.add(ext.pkg)
            val installed = ext.pkg in installedSet
            val installedVersion = if (installed) installedVersions[ext.pkg] else null
            val hasUpdate = installed && isVersionNewer(ext.version, installedVersion)
            val unchanged = ext.isInstalled == installed &&
                ext.installedVersion == installedVersion &&
                ext.hasUpdate == hasUpdate
            result.add(
                if (unchanged) {
                    ext
                } else {
                    ext.copy(
                        isInstalled = installed,
                        installedVersion = installedVersion,
                        hasUpdate = hasUpdate
                    )
                }
            )
        }
        for (installedPkg in installedSet) {
            if (installedPkg !in presentPkgs) {
                val simpleName = installedPkg.substringAfterLast(".").replaceFirstChar { it.uppercase() }
                val installedVersion = installedVersions[installedPkg]
                result.add(
                    ExtensionMeta(
                        name = simpleName,
                        pkg = installedPkg,
                        apkUrl = "",
                        version = installedVersion ?: "Installed",
                        lang = "all",
                        isInstalled = true,
                        installedVersion = installedVersion,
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

    fun packageForSource(source: CatalogueSource): String? = sourcePackages[source.id]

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
        val installedVersions = readInstalledVersions(context, installedSet)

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

        mergeAndSortExtensions(baseList, installedSet, installedVersions)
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
        val lock = installLocks.getOrPut(meta.pkg) { Any() }
        synchronized(lock) {
            runCatching {
                val dir = getExtensionsDir(context)
                val targetFile = File(dir, "${meta.pkg}.apk")
                val tempFile = File(dir, "${meta.pkg}.tmp")

                // Another update (for example the background updater) may have already
                // installed this exact version while we were waiting for the lock.
                val installedVersion = readApkVersion(context, targetFile)
                if (targetFile.exists() && installedVersion != null &&
                    !isVersionNewer(meta.version, installedVersion)
                ) {
                    onProgress(100)
                    return@synchronized runCatching { loadSourcesFromApk(context, targetFile) }
                }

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
    }

    suspend fun updateInstalledExtensionIfOutdated(context: Context, pkg: String): ExtensionMeta? {
        return withContext(Dispatchers.IO) {
            val meta = fetchAvailableExtensions(context, forceRefresh = false)
                .firstOrNull { it.pkg == pkg }
                ?: return@withContext null
            if (!meta.isInstalled || !meta.hasUpdate || meta.apkUrl.isBlank()) {
                return@withContext null
            }
            val result = installExtension(context, meta)
            if (result.isSuccess) {
                meta.copy(
                    isInstalled = true,
                    installedVersion = meta.version,
                    hasUpdate = false
                )
            } else {
                null
            }
        }
    }

    suspend fun updateOutdatedExtensions(context: Context): List<ExtensionMeta> {
        return withContext(Dispatchers.IO) {
            val outdated = fetchAvailableExtensions(context, forceRefresh = true)
                .filter { it.isInstalled && it.hasUpdate && it.apkUrl.isNotBlank() }
            val updated = mutableListOf<ExtensionMeta>()
            for (ext in outdated) {
                if (installExtension(context, ext).isSuccess) {
                    updated.add(
                        ext.copy(
                            isInstalled = true,
                            installedVersion = ext.version,
                            hasUpdate = false
                        )
                    )
                }
            }
            updated
        }
    }

    fun uninstallExtension(context: Context, pkg: String): Boolean {
        loadedSources.remove(pkg)
        loadedByApkName.remove("$pkg.apk")
        sourcePackages.keys
            .filter { sourcePackages[it] == pkg }
            .forEach { sourcePackages.remove(it) }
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
        catalogueSources.forEach { source -> sourcePackages[source.id] = pkgInfo.packageName }
        return catalogueSources
    }
}
