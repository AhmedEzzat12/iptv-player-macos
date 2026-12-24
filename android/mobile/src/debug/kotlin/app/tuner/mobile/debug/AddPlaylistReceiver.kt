package app.tuner.mobile.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.tuner.core.models.Source
import app.tuner.mobile.app
import kotlinx.coroutines.launch

/**
 * Debug builds only, until the playlist editor lands (phase 2): adds an Xtream playlist and syncs it, so screens can be
 * checked against the test kit (scripts/testkit). Everything comes from the extras; nothing is built in:
 *
 *   adb shell am broadcast -n app.antenna.player.debug/app.tuner.mobile.debug.AddPlaylistReceiver \
 *     --es name "Test Kit" --es url http://10.0.2.2:8765 --es username test --es password test
 *
 * Logs only the outcome, never the URL or the login.
 */
class AddPlaylistReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val url = intent.getStringExtra("url") ?: return
        val source = Source(
            name = intent.getStringExtra("name") ?: "Test Kit",
            kind = Source.Kind.XTREAM,
            url = url,
            username = intent.getStringExtra("username"),
            password = intent.getStringExtra("password"),
        )
        val pending = goAsync()
        val app = context.app
        app.scope.launch {
            try {
                app.library.save(source)
                runCatching { app.sync.sync(source.id) }
                    .onSuccess { Log.i(TAG, "added and synced ${source.id}") }
                    .onFailure { Log.w(TAG, "added ${source.id}; sync failed: ${it.javaClass.simpleName}") }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "AddPlaylist"
    }
}
