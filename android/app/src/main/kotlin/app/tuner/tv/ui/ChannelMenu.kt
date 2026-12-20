package app.tuner.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.tuner.core.models.Channel
import app.tuner.tv.app
import kotlinx.coroutines.launch

/** Long-press on a channel's card: watch it, or add it to (or remove it from) Favorites. */
@Composable
fun ChannelMenu(channel: Channel, onWatch: () -> Unit, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
    ItemMenu(channel.displayName, listOf(
        MenuAction("Watch", onWatch),
        MenuAction(if (channel.isFavorite) "Remove from favorites" else "Add to favorites") {
            app.scope.launch { app.library.setFavorite(channel.id, !channel.isFavorite) }
        },
    ), onDismiss)
}
