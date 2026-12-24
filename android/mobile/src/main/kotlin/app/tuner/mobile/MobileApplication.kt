package app.tuner.mobile

import android.app.Application
import app.tuner.data.AppDatabase
import app.tuner.data.Library
import app.tuner.data.StreamResolver
import app.tuner.data.SyncService
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.crossfade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * App-wide services for the phone app, created once.
 *
 * Interim (phase 0): the same wiring as the TV app's TunerApplication. Phase 1 of the phone design moves the shared
 * container (and Prefs) into `:shared`, and both apps use that instead.
 */
class MobileApplication : Application(), SingletonImageLoader.Factory {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database by lazy { AppDatabase.get(this) }
    val library by lazy { Library(database) }
    val sync by lazy { SyncService(library, cacheDir) }
    val resolver by lazy { StreamResolver(library, sync) }

    /** Phones have more memory than TV boxes but still scroll long poster grids: a bounded cache, as on TV. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.20).build() }
        .crossfade(true)
        .build()
}

val android.content.Context.app: MobileApplication get() = applicationContext as MobileApplication
