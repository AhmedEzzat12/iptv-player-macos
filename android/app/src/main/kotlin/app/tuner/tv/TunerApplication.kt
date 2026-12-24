package app.tuner.tv

import app.tuner.shared.AntennaApplication
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.crossfade

/** The TV app's services: the shared ones plus what only Google TV has. */
class TunerApplication : AntennaApplication(), SingletonImageLoader.Factory {
    /** A title to play, from Google TV's Continue watching row (see WatchNext). */
    val playRequests = kotlinx.coroutines.flow.MutableStateFlow<android.net.Uri?>(null)

    /** Posters and logos dominate memory on TV boxes: a bounded memory cache. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.15).build() }
        .crossfade(true)
        .build()
}

val android.content.Context.app: TunerApplication get() = applicationContext as TunerApplication
