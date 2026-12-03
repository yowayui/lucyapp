package app.lucy

import android.app.Application
import app.lucy.data.db.UserDatabase
import app.lucy.data.source.NetworkClient
import app.lucy.data.update.ChapterUpdateScheduler
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar
import uy.kohesive.injekt.api.addSingleton
import uy.kohesive.injekt.api.addSingletonFactory
import uy.kohesive.injekt.api.get

class LucyApp : Application(), ImageLoaderFactory {

    lateinit var userDb: UserDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        userDb = UserDatabase.getInstance(this)

        if (userDb.getSetting("daily_update_enabled", "true") == "true") {
            ChapterUpdateScheduler.scheduleDaily(this)
        }

        // Initialize Injekt for Keiyoushi extension compatibility
        Injekt.importModule(object : InjektModule {
            override fun InjektRegistrar.registerInjectables() {
                addSingleton<android.content.Context>(this@LucyApp)
                addSingleton<Application>(this@LucyApp)
                addSingletonFactory<Json> {
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        explicitNulls = false
                    }
                }
                addSingletonFactory<eu.kanade.tachiyomi.network.NetworkHelper> {
                    eu.kanade.tachiyomi.network.NetworkHelper(this@LucyApp)
                }
                addSingletonFactory<eu.kanade.tachiyomi.network.JavaScriptEngine> {
                    eu.kanade.tachiyomi.network.JavaScriptEngine(this@LucyApp)
                }
                addSingletonFactory<OkHttpClient> {
                    Injekt.get<eu.kanade.tachiyomi.network.NetworkHelper>().client
                }
            }
        })
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(NetworkClient.okHttp)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(250L * 1024 * 1024) // 250 MB disk cache
                    .build()
            }
            .respectCacheHeaders(false)
            .networkCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }
}
