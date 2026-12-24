package app.tuner.mobile.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import app.tuner.mobile.R
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

// Routes. Each tab is a nested graph, so it keeps its own back stack while another tab is open (NAV-2).
@Serializable private data object HomeGraph
@Serializable private data object HomeRoot
@Serializable private data object LiveGraph
@Serializable private data object LiveRoot
@Serializable private data object MoviesGraph
@Serializable private data object MoviesRoot
@Serializable private data object ShowsGraph
@Serializable private data object ShowsRoot
@Serializable private data object SearchGraph
@Serializable private data object SearchRoot
@Serializable private data object SettingsRoute

/** The five tabs of the iPhone app, in its order (NAV-1). */
private enum class Tab(
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
    val graph: Any,
    val graphClass: KClass<*>,
    val root: Any,
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, HomeGraph, HomeGraph::class, HomeRoot),
    LIVE(R.string.nav_live, Icons.Filled.LiveTv, Icons.Outlined.LiveTv, LiveGraph, LiveGraph::class, LiveRoot),
    MOVIES(R.string.nav_movies, Icons.Filled.Movie, Icons.Outlined.Movie, MoviesGraph, MoviesGraph::class, MoviesRoot),
    SHOWS(R.string.nav_shows, Icons.Filled.Tv, Icons.Outlined.Tv, ShowsGraph, ShowsGraph::class, ShowsRoot),
    SEARCH(R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search, SearchGraph, SearchGraph::class, SearchRoot),
}

/** The app's frame: the tab bar and each tab's pages. Settings covers the tabs (Android's convention for it). */
@Composable
fun AppShell() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val current = Tab.entries.firstOrNull { destination.isIn(it) }
    // Bumped by re-tapping Search; the field takes focus on each bump (NAV-5).
    var searchFocusRequests by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            if (current != null) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        val selected = tab == current
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (selected) reselect(nav, tab, onSearchAgain = { searchFocusRequests++ })
                                else select(nav, tab)
                            },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val openSettings = remember(nav) { { nav.navigate(SettingsRoute) { launchSingleTop = true } } }
        NavHost(nav, startDestination = HomeGraph, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            navigation<HomeGraph>(startDestination = HomeRoot) {
                composable<HomeRoot> { HomeScreen(onOpenSettings = openSettings) }
            }
            navigation<LiveGraph>(startDestination = LiveRoot) {
                composable<LiveRoot> { PlaceholderScreen(R.string.nav_live, onOpenSettings = openSettings) }
            }
            navigation<MoviesGraph>(startDestination = MoviesRoot) {
                composable<MoviesRoot> { PlaceholderScreen(R.string.nav_movies, onOpenSettings = openSettings) }
            }
            navigation<ShowsGraph>(startDestination = ShowsRoot) {
                composable<ShowsRoot> { PlaceholderScreen(R.string.nav_shows, onOpenSettings = openSettings) }
            }
            navigation<SearchGraph>(startDestination = SearchRoot) {
                composable<SearchRoot> { SearchScreen(focusRequests = searchFocusRequests, onOpenSettings = openSettings) }
            }
            composable<SettingsRoute> { SettingsScreen(onBack = { nav.popBackStack() }) }
        }
    }
}

private fun NavDestination?.isIn(tab: Tab): Boolean = this?.hierarchy?.any { it.hasRoute(tab.graphClass) } == true

/** Switching tabs: the old tab's stack is saved and the new one's restored where it was left. */
private fun select(nav: NavHostController, tab: Tab) {
    nav.navigate(tab.graph) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Tapping the open tab again (NAV-4, NAV-5): back to its top page, closing any movie or show page on it. Search
 * already at its top page puts the cursor in its field instead.
 */
private fun reselect(nav: NavHostController, tab: Tab, onSearchAgain: () -> Unit) {
    val atRoot = nav.currentBackStackEntry?.destination?.hasRoute(tab.root::class) == true
    if (atRoot) {
        if (tab == Tab.SEARCH) onSearchAgain()
    } else {
        nav.popBackStack(tab.root, inclusive = false)
    }
}
