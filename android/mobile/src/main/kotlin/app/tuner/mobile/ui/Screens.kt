package app.tuner.mobile.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tuner.core.models.Source
import app.tuner.data.Change
import app.tuner.mobile.R
import app.tuner.mobile.app

/** A tab's top page: its title bar with Settings (NAV-3), then the page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabPage(@StringRes title: Int, onOpenSettings: () -> Unit, content: @Composable (Modifier) -> Unit) {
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

/**
 * Home. Until the library screens land (phase 2) it shows the Welcome screen while there are no playlists (ONB-1),
 * and nothing while the playlist list is still loading, so Welcome never flashes at launch (ONB-2).
 */
@Composable
fun HomeScreen(onOpenSettings: () -> Unit) {
    val app = LocalContext.current.app
    val sources by produceState<List<Source>?>(initialValue = null) {
        value = runCatching { app.library.sources() }.getOrDefault(emptyList())
        app.database.changes.collect { if (it == Change.LIBRARY) value = runCatching { app.library.sources() }.getOrDefault(emptyList()) }
    }
    TabPage(R.string.nav_home, onOpenSettings) { modifier ->
        when {
            sources == null -> Box(modifier.fillMaxSize())
            sources.orEmpty().isEmpty() -> Welcome(modifier)
            else -> ComingLater(modifier)
        }
    }
}

@Composable
private fun Welcome(modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(stringResource(R.string.welcome_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.welcome_disclaimer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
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

/** The first build's Settings panes (phone design → First build), filled in during phase 4. */
private val settingsPanes = listOf("Playlists", "Playback", "Guide & Library", "Metadata", "Appearance", "About")

/** Settings: a full-screen list of panes over the tabs, the Android convention (§16 of the requirements). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            settingsPanes.forEach { pane ->
                item(pane) {
                    ListItem(
                        headlineContent = { Text(pane) },
                        supportingContent = { Text(stringResource(R.string.coming_later)) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
