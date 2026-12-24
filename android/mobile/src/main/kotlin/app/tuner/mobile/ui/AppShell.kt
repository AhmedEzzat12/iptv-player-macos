package app.tuner.mobile.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.navigation.toRoute
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.Source
import app.tuner.mobile.R
import app.tuner.mobile.ui.player.PlayerScreen
import app.tuner.player.PlaybackItem
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

// Per-tab nested graphs keep independent back stacks (NAV-2) and clean re-tap popping to root (NAV-4).
@Serializable private data object HomeGraph
@Serializable private data object HomeRoot
@Serializable private data class HomeMovieRoute(val id: String)
@Serializable private data class HomeSeriesRoute(val id: String)

@Serializable private data object LiveGraph
@Serializable private data object LiveRoot

@Serializable private data object MoviesGraph
@Serializable private data object MoviesRoot
@Serializable private data class MoviesDetailRoute(val id: String)

@Serializable private data object ShowsGraph
@Serializable private data object ShowsRoot
@Serializable private data class ShowsDetailRoute(val id: String)

@Serializable private data object SearchGraph
@Serializable private data object SearchRoot
@Serializable private data class SearchMovieRoute(val id: String)
@Serializable private data class SearchSeriesRoute(val id: String)

// Full-screen Settings routes (bottom bar hidden).
@Serializable private data object SettingsRoute
@Serializable private data object PlaylistsRoute
@Serializable private data object HiddenRoute
@Serializable private data object PlaybackSettingsRoute
@Serializable private data object GuideLibrarySettingsRoute
@Serializable private data object MetadataSettingsRoute
@Serializable private data object AppearanceSettingsRoute
@Serializable private data object AboutSettingsRoute
@Serializable private data class PlaylistEditorRoute(val kind: String, val id: String? = null)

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

/**
 * Edge-to-edge app shell: full-bleed heroes run behind the status bar and content scrolls under the floating dark
 * capsule tab bar (no fake glass sheen). The persistent player renders above everything.
 */
@Composable
fun AppShell() {
    val palette = AntennaPalette.colors
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val current = Tab.entries.firstOrNull { destination.isIn(it) }
    var lastTab by remember { mutableStateOf(Tab.HOME) }
    if (current != null && current != lastTab) lastTab = current
    var searchFocusRequests by rememberSaveable { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf<PlaybackItem?>(null) }

    Box(Modifier.fillMaxSize().background(palette.canvas)) {
        val openSettings = remember(nav) { { nav.navigate(SettingsRoute) { launchSingleTop = true } } }
        val addPlaylist: (Source.Kind) -> Unit = remember(nav) { { nav.navigate(PlaylistEditorRoute(it.raw)) { launchSingleTop = true } } }
        val play: (PlaybackItem) -> Unit = { playing = it }

        NavHost(
            navController = nav,
            startDestination = HomeGraph,
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) {
                    fadeIn(tween(150, easing = CinemaEaseOut))
                } else {
                    slideInHorizontally(tween(280, easing = CinemaEaseOut)) { (it * 0.28f).toInt() } +
                        fadeIn(tween(200, easing = CinemaEaseOut))
                }
            },
            exitTransition = {
                if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) {
                    fadeOut(tween(110))
                } else {
                    slideOutHorizontally(tween(260, easing = CinemaEaseOut)) { -(it * 0.10f).toInt() } +
                        fadeOut(tween(200), targetAlpha = 0.85f)
                }
            },
            popEnterTransition = {
                if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) {
                    fadeIn(tween(150, easing = CinemaEaseOut))
                } else {
                    slideInHorizontally(tween(240, easing = CinemaEaseOut)) { -(it * 0.10f).toInt() } +
                        fadeIn(tween(180), initialAlpha = 0.85f)
                }
            },
            popExitTransition = {
                if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) {
                    fadeOut(tween(110))
                } else {
                    slideOutHorizontally(tween(240, easing = CinemaEaseOut)) { (it * 0.28f).toInt() } +
                        fadeOut(tween(180))
                }
            },
        ) {
            navigation<HomeGraph>(startDestination = HomeRoot) {
                composable<HomeRoot> {
                    HomeScreen(
                        isPlayerOpen = playing != null,
                        onOpenSettings = openSettings,
                        onOpenPlaylists = { nav.navigate(PlaylistsRoute) { launchSingleTop = true } },
                        onAddPlaylist = addPlaylist,
                        onOpenLive = { select(nav, Tab.LIVE) },
                        onOpenMovie = { nav.navigate(HomeMovieRoute(it)) { launchSingleTop = true } },
                        onOpenSeries = { nav.navigate(HomeSeriesRoute(it)) { launchSingleTop = true } },
                        onPlay = play,
                    )
                }
                composable<HomeMovieRoute> { backStack ->
                    MovieDetailScreen(backStack.toRoute<HomeMovieRoute>().id, onBack = { nav.popBackStack() }, onPlay = play)
                }
                composable<HomeSeriesRoute> { backStack ->
                    SeriesDetailScreen(backStack.toRoute<HomeSeriesRoute>().id, onBack = { nav.popBackStack() }, onPlay = play)
                }
            }
            navigation<LiveGraph>(startDestination = LiveRoot) {
                composable<LiveRoot> { LiveScreen(openSettings, addPlaylist, play) }
            }
            navigation<MoviesGraph>(startDestination = MoviesRoot) {
                composable<MoviesRoot> {
                    VodBrowseScreen(
                        kind = CategoryKind.MOVIE,
                        onOpenSettings = openSettings,
                        onAddPlaylist = addPlaylist,
                        onOpenDetail = { nav.navigate(MoviesDetailRoute(it)) { launchSingleTop = true } },
                        onPlay = play,
                    )
                }
                composable<MoviesDetailRoute> { backStack ->
                    MovieDetailScreen(backStack.toRoute<MoviesDetailRoute>().id, onBack = { nav.popBackStack() }, onPlay = play)
                }
            }
            navigation<ShowsGraph>(startDestination = ShowsRoot) {
                composable<ShowsRoot> {
                    VodBrowseScreen(
                        kind = CategoryKind.SERIES,
                        onOpenSettings = openSettings,
                        onAddPlaylist = addPlaylist,
                        onOpenDetail = { nav.navigate(ShowsDetailRoute(it)) { launchSingleTop = true } },
                        onPlay = play,
                    )
                }
                composable<ShowsDetailRoute> { backStack ->
                    SeriesDetailScreen(backStack.toRoute<ShowsDetailRoute>().id, onBack = { nav.popBackStack() }, onPlay = play)
                }
            }
            navigation<SearchGraph>(startDestination = SearchRoot) {
                composable<SearchRoot> {
                    SearchScreen(
                        focusRequests = searchFocusRequests,
                        onOpenSettings = openSettings,
                        onOpenMovie = { nav.navigate(SearchMovieRoute(it)) { launchSingleTop = true } },
                        onOpenSeries = { nav.navigate(SearchSeriesRoute(it)) { launchSingleTop = true } },
                        onPlay = play,
                    )
                }
                composable<SearchMovieRoute> { backStack ->
                    MovieDetailScreen(backStack.toRoute<SearchMovieRoute>().id, onBack = { nav.popBackStack() }, onPlay = play)
                }
                composable<SearchSeriesRoute> { backStack ->
                    SeriesDetailScreen(backStack.toRoute<SearchSeriesRoute>().id, onBack = { nav.popBackStack() }, onPlay = play)
                }
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    onBack = { nav.popBackStack() },
                    onPlaylists = { nav.navigate(PlaylistsRoute) },
                    onHidden = { nav.navigate(HiddenRoute) },
                    onPlayback = { nav.navigate(PlaybackSettingsRoute) },
                    onGuideLibrary = { nav.navigate(GuideLibrarySettingsRoute) },
                    onMetadata = { nav.navigate(MetadataSettingsRoute) },
                    onAppearance = { nav.navigate(AppearanceSettingsRoute) },
                    onAbout = { nav.navigate(AboutSettingsRoute) },
                )
            }
            composable<HiddenRoute> { HiddenScreen(onBack = { nav.popBackStack() }) }
            composable<PlaybackSettingsRoute> { PlaybackSettingsScreen(onBack = { nav.popBackStack() }) }
            composable<GuideLibrarySettingsRoute> { GuideLibrarySettingsScreen(onBack = { nav.popBackStack() }) }
            composable<MetadataSettingsRoute> { MetadataSettingsScreen(onBack = { nav.popBackStack() }) }
            composable<AppearanceSettingsRoute> { AppearanceSettingsScreen(onBack = { nav.popBackStack() }) }
            composable<AboutSettingsRoute> { AboutSettingsScreen(onBack = { nav.popBackStack() }) }
            composable<PlaylistsRoute> {
                PlaylistsScreen(onBack = { nav.popBackStack() }, onAdd = addPlaylist, onEdit = { nav.navigate(PlaylistEditorRoute("", it)) })
            }
            composable<PlaylistEditorRoute> { backStack ->
                val route = backStack.toRoute<PlaylistEditorRoute>()
                PlaylistEditorScreen(route.id, Source.Kind.of(route.kind) ?: Source.Kind.M3U, onDone = { nav.popBackStack() })
            }
        }

        AnimatedVisibility(
            visible = current != null,
            enter = slideInVertically(tween(240, easing = CinemaEaseOut)) { it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(180, easing = CinemaEaseInOut)) { it } + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        ) {
            Box(Modifier.fillMaxWidth()) {
                // Soft edge fade so scrolled posters dissolve smoothly behind the floating capsule.
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(104.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.55f to palette.canvas.copy(alpha = 0.65f),
                                1.0f to palette.canvas.copy(alpha = 0.94f),
                            ),
                        ),
                )
                FloatingTabBar(
                    current = current ?: lastTab,
                    onSelect = { tab ->
                        if (tab == current) reselect(nav, tab, onSearchAgain = { searchFocusRequests++ })
                        else select(nav, tab)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        playing?.let { item -> key(item) { PlayerScreen(item, onClose = { playing = null }) } }
    }
}

@Composable
private fun FloatingTabBar(current: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val palette = AntennaPalette.colors
    Surface(
        shape = RoundedCornerShape(31.dp),
        color = palette.navBar,
        border = BorderStroke(0.75.dp, palette.hairline),
        shadowElevation = 12.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .fillMaxWidth()
            .height(62.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            val tabWidth = maxWidth / Tab.entries.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * current.ordinal,
                animationSpec = cinemaSpring(dampingRatio = 0.80f, stiffness = 480f),
                label = "tabIndicator",
            )
            // Single spring-gliding highlight capsule behind the active tab.
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(26.dp))
                    .background(palette.accent.copy(alpha = 0.16f)),
            )
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Tab.entries.forEach { tab ->
                    val isSelected = tab == current
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) palette.accent else palette.inkSecondary,
                        animationSpec = tween(160, easing = CinemaEaseOut),
                        label = "tabColor",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 1f,
                        animationSpec = cinemaSpring(),
                        label = "tabIconScale",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(tab) },
                            )
                            .semantics { selected = isSelected },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                            Text(
                                text = stringResource(tab.label),
                                color = fg,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = 0.1.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun NavDestination?.isIn(tab: Tab): Boolean = this?.hierarchy?.any { it.hasRoute(tab.graphClass) } == true

private fun NavDestination?.isTabRoot(): Boolean = this != null && Tab.entries.any { hasRoute(it.root::class) }

private fun select(nav: NavHostController, tab: Tab) {
    nav.navigate(tab.graph) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun reselect(nav: NavHostController, tab: Tab, onSearchAgain: () -> Unit) {
    val atRoot = nav.currentBackStackEntry?.destination?.hasRoute(tab.root::class) == true
    if (atRoot) {
        if (tab == Tab.SEARCH) onSearchAgain()
    } else {
        nav.popBackStack(tab.root, inclusive = false)
    }
}
