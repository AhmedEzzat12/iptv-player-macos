package app.tuner.mobile

import app.tuner.shared.AntennaApplication
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.crossfade

/** The phone app's services: the shared ones, and a picture cache sized for phones. */
class MobileApplication : AntennaApplication(), SingletonImageLoader.Factory {
    /** Phones have more memory than TV boxes but still scroll long poster grids: a bounded cache, as on TV. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.20).build() }
        .crossfade(true)
        .build()
}

val android.content.Context.app: MobileApplication get() = applicationContext as MobileApplication
