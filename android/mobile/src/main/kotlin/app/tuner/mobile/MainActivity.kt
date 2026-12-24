package app.tuner.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.tuner.mobile.ui.AntennaTheme
import app.tuner.mobile.ui.AppShell
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Heroes run under the status bar (NAV-6): draw edge to edge and let each screen pad itself.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Playlists older than their refresh interval update shortly after launch (SYN-2). The intervals are the Apple
        // defaults until Prefs moves to :shared (phase 1).
        app.scope.launch {
            delay(3000)
            runCatching { app.sync.refreshStale(LIVE_REFRESH_HOURS, VOD_REFRESH_HOURS) }
        }
        setContent {
            AntennaTheme { AppShell() }
        }
    }

    private companion object {
        const val LIVE_REFRESH_HOURS = 6
        const val VOD_REFRESH_HOURS = 24
    }
}
