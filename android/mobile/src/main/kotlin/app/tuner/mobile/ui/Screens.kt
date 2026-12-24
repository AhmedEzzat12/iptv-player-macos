package app.tuner.mobile.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.Channel
import app.tuner.core.models.Source
import app.tuner.data.Change
import app.tuner.mobile.R
import app.tuner.mobile.app
import kotlinx.coroutines.launch

/** A tab's top page: its title bar with Settings (NAV-3), then the page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabPage(@StringRes title: Int, onOpenSettings: () -> Unit, content: @Composable (Modifier) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
            )
        },
    ) { padding -> content(Modifier.padding(padding)) }
}

/** Home. Until its rows land it's the Welcome screen while there are no playlists (ONB-1), and a pointer to Live TV after. */
@Composable
fun HomeScreen(onOpenSettings: () -> Unit, onAddPlaylist: (Source.Kind) -> Unit, onOpenLive: () -> Unit) {
    val sources by rememberSources()
    TabPage(R.string.nav_home, onOpenSettings) { modifier ->
        val list = sources
        when {
            list == null -> Box(modifier.fillMaxSize())
            list.isEmpty() -> Welcome(modifier, onAddPlaylist)
            else -> EmptyState("Home comes in a later phase", "Your channels are in Live TV.", modifier, "Open Live TV", onOpenLive)
        }
    }
}

/** A tab whose screen comes in a later phase. */
@Composable
fun PlaceholderScreen(@StringRes title: Int, onOpenSettings: () -> Unit) {
    TabPage(title, onOpenSettings) { ComingLater(it) }
}

@Composable
private fun ComingLater(modifier: Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.coming_later), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Search. The field takes focus each time `focusRequests` grows (re-tapping the Search tab, NAV-5); arriving on the
 * tab leaves the keyboard closed so results and the tab bar stay visible.
 */
@Composable
fun SearchScreen(focusRequests: Int, onOpenSettings: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Requests made before this visit are already answered: only a re-tap while Search is open counts. (Comparing with
    // 0 refocused the field on every later visit, opening the keyboard on plain arrival.)
    var handledRequests by rememberSaveable { mutableIntStateOf(focusRequests) }
    LaunchedEffect(focusRequests) {
        if (focusRequests > handledRequests) {
            handledRequests = focusRequests
            focus.requestFocus()
            // Focusing a field that already has focus doesn't bring the keyboard back on its own.
            keyboard?.show()
        }
    }
    TabPage(R.string.nav_search, onOpenSettings) { modifier ->
        Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            ComingLater(Modifier)
        }
    }
}

/** Settings: a full-screen list of panes over the tabs, the Android convention (§16 of the requirements). */
@Composable
fun SettingsScreen(onBack: () -> Unit, onPlaylists: () -> Unit, onHidden: () -> Unit) {
    PushedPage(stringResource(R.string.settings), onBack) { modifier ->
        LazyColumn(modifier.fillMaxSize()) {
            item { Pane("Playlists", "Add, edit, refresh and remove", onPlaylists) }
            item { Pane("Hidden", "Channels and categories you've hidden", onHidden) }
            listOf("Playback", "Guide & Library", "Metadata", "Appearance", "About").forEach { pane ->
                item(pane) { Pane(pane, stringResource(R.string.coming_later), null) }
            }
        }
    }
}

@Composable
private fun Pane(title: String, detail: String, onClick: (() -> Unit)?) {
    ListItem(
        headlineContent = { Text(title) }, supportingContent = { Text(detail) },
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier.alpha(0.5f),
    )
    HorizontalDivider()
}

/** Settings → Hidden: the way back for channels and categories hidden from their menus. */
@Composable
fun HiddenScreen(onBack: () -> Unit) {
    val app = LocalContext.current.app
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Triple<String, String, CategoryKind>>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        suspend fun load() { channels = app.library.hiddenChannels(); categories = app.library.hiddenCategories(); loaded = true }
        load()
        app.database.changes.collect { if (it != Change.GUIDE) load() }
    }
    PushedPage("Hidden", onBack) { modifier ->
        if (loaded && channels.isEmpty() && categories.isEmpty()) EmptyState("Nothing is hidden", "Hold a channel or category in Live TV to hide it.", modifier)
        else LazyColumn(modifier.fillMaxSize()) {
            items(categories, key = { "category" + it.first }) { (id, name, kind) ->
                HiddenRow(name, when (kind) { CategoryKind.LIVE -> "Live TV category"; CategoryKind.MOVIE -> "Movies category"; else -> "TV Shows category" }) {
                    app.scope.launch { app.library.setCategoryHidden(id, false) }
                }
            }
            items(channels, key = { "channel" + it.id }) { channel ->
                HiddenRow(channel.displayName, "Channel") { app.scope.launch { app.library.setChannelHidden(channel.id, false) } }
            }
        }
    }
}

@Composable
private fun HiddenRow(name: String, detail: String, onShow: () -> Unit) {
    ListItem(headlineContent = { Text(name) }, supportingContent = { Text(detail) }, trailingContent = { TextButton(onClick = onShow) { Text("Show") } })
}
