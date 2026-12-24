package app.tuner.shared

import android.app.Application
import android.content.Context
import android.util.Log
import app.tuner.core.metadata.MetadataService
import app.tuner.core.skip.SkipSegmentService
import app.tuner.data.AppDatabase
import app.tuner.data.Library
import app.tuner.data.StreamResolver
import app.tuner.data.SyncService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** App-wide services (one database, one sync service), created once. The TV and phone apps' Application classes extend it. */
abstract class AntennaApplication : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database by lazy { AppDatabase.get(this) }
    val library by lazy { Library(database) }
    val sync by lazy { SyncService(library, cacheDir) }
    val resolver by lazy { StreamResolver(library, sync) }
    val metadata by lazy { MetadataService(library).apply { onLookup = { Log.i("Metadata", it) } } }
    val prefs by lazy { Prefs(this) }
    val skips by lazy { SkipSegmentService(library.skipCache) }
    /** What each screen last showed, so coming back to it draws at once (see ScreenMemory). */
    val screens = ScreenMemory()
}

val Context.antenna: AntennaApplication get() = applicationContext as AntennaApplication
