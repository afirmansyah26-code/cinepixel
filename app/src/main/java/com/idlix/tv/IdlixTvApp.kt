package com.idlix.tv

import android.app.Application
import androidx.annotation.StringRes
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.idlix.tv.data.api.ApiClient
import com.idlix.tv.data.local.PlayerAppearanceStore
import kotlinx.coroutines.Dispatchers

class IdlixTvApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        appContext = this
        PlayerAppearanceStore.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(ApiClient.okHttpClient)
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .decoderDispatcher(Dispatchers.IO)
            .fetcherDispatcher(Dispatchers.IO)
            .transformationDispatcher(Dispatchers.IO)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.30)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(150L * 1024 * 1024) // 150 MB
                    .build()
            }
            .crossfade(false)
            .build()
    }

    companion object {
        lateinit var appContext: Application
            private set

        fun str(@StringRes resId: Int, fallback: String, vararg args: Any): String {
            return if (::appContext.isInitialized) {
                runCatching {
                    if (args.isEmpty()) appContext.getString(resId)
                    else appContext.getString(resId, *args)
                }.getOrDefault(fallback)
            } else {
                fallback
            }
        }
    }
}
