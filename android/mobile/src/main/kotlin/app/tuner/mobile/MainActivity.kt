package app.tuner.mobile

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import app.tuner.mobile.ui.AntennaAccent
import app.tuner.mobile.ui.AntennaTheme
import app.tuner.mobile.ui.AppShell
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Playlists older than their refresh interval update shortly after launch (SYN-2).
        if (savedInstanceState == null) app.scope.launch {
            delay(3000)
            runCatching { app.sync.refreshStale(app.prefs.liveRefreshHours, app.prefs.vodRefreshHours) }
        }
        setContent {
            val prefs = app.prefs
            val darkTheme = if (prefs.followSystemAppearance) isSystemInDarkTheme() else true
            val accent = AntennaAccent.of(prefs.accentRaw)
            SideEffect {
                val style = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            AntennaTheme(darkTheme = darkTheme, accent = accent) {
                AppShell()
            }
        }
    }

    /** Turning the phone or switching appearance keeps the activity (playback goes on). */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val darkTheme = if (app.prefs.followSystemAppearance) {
            (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
        val style = if (darkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
