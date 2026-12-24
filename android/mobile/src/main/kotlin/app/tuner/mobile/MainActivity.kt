package app.tuner.mobile

import android.content.res.Configuration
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
        // Playlists older than their refresh interval update shortly after launch (SYN-2).
        if (savedInstanceState == null) app.scope.launch {
            delay(3000)
            runCatching { app.sync.refreshStale(app.prefs.liveRefreshHours, app.prefs.vodRefreshHours) }
        }
        setContent {
            AntennaTheme { AppShell() }
        }
    }

    /** Turning the phone or switching to dark keeps the activity (playback goes on); only the bar icons need redoing. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }
}
