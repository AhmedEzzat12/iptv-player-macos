package app.tuner.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tuner.core.models.Channel
import app.tuner.core.models.Movie
import app.tuner.core.models.Program
import app.tuner.core.models.RecentSearches
import app.tuner.core.models.Series
import app.tuner.core.models.VODItem
import app.tuner.data.Library
import app.tuner.mobile.R
import app.tuner.mobile.app
import app.tuner.player.PlaybackItem
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.time.Instant

private enum class SearchScope(val label: String) {
    ALL("All"), CHANNELS("Channels"), ON_TV("On TV"), MOVIES("Movies"), SHOWS("TV Shows")
}

/**
 * Multi-source Search (SRC-1…SRC-3): channels, live/upcoming/catch-up programmes, movies and TV shows.
 * Arriving on the tab leaves the keyboard closed; re-tapping Search focuses the field and opens it (NAV-5).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    focusRequests: Int,
    onOpenSettings: () -> Unit,
    onOpenMovie: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onPlay: (PlaybackItem) -> Unit,
) {
    val app = LocalContext.current.app
    val palette = AntennaPalette.colors
    var query by rememberSaveable { mutableStateOf("") }
    var scopeFilter by rememberSaveable { mutableStateOf(SearchScope.ALL) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var handledRequests by rememberSaveable { mutableIntStateOf(focusRequests) }

    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var onTv by remember { mutableStateOf<List<Pair<Channel, Program>>>(emptyList()) }
    var movies by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var shows by remember { mutableStateOf<List<Series>>(emptyList()) }
    var browseMovies by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var browseShows by remember { mutableStateOf<List<Series>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(focusRequests) {
        if (focusRequests > handledRequests) {
            handledRequests = focusRequests
            focus.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(Unit) {
        browseMovies = app.library.movies(limit = 18)
        browseShows = app.library.series(limit = 18)
    }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            channels = emptyList(); onTv = emptyList(); movies = emptyList(); shows = emptyList(); searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(250)
        coroutineScope {
            val ch = async { app.library.channels(Library.ChannelScope.All, q, limit = 40) }
            val pr = async { app.library.searchPrograms(q, limit = 40) }
            val mv = async { app.library.movies(search = q, limit = 40) }
            val sr = async { app.library.series(search = q, limit = 40) }
            val progResults = pr.await()
            val byKey = if (progResults.isEmpty()) emptyMap()
            else app.library.channels(Library.ChannelScope.All).filter { it.epgKey != null }.associateBy { it.epgKey!! }
            channels = ch.await()
            onTv = progResults.mapNotNull { p -> byKey[p.epgKey]?.let { it to p } }
            movies = mv.await()
            shows = sr.await()
        }
        searching = false
    }

    fun rememberSearch() {
        app.prefs.recentSearches = RecentSearches.remember(app.prefs.recentSearches, query)
    }

    val now = Instant.now()
    val hasResults = channels.isNotEmpty() || onTv.isNotEmpty() || movies.isNotEmpty() || shows.isNotEmpty()
    val recent = app.prefs.recentSearches

    Column(Modifier.fillMaxSize().background(palette.canvas)) {
        TabHeader(title = stringResource(R.string.nav_search), onOpenSettings = onOpenSettings)
        CinemaSearchBar(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.search_hint),
            focusRequester = focus,
            onSearch = { rememberSearch(); keyboard?.hide() },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (query.isNotBlank() && hasResults) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SearchScope.entries) { s ->
                    val count = when (s) {
                        SearchScope.ALL -> channels.size + onTv.size + movies.size + shows.size
                        SearchScope.CHANNELS -> channels.size
                        SearchScope.ON_TV -> onTv.size
                        SearchScope.MOVIES -> movies.size
                        SearchScope.SHOWS -> shows.size
                    }
                    if (s == SearchScope.ALL || count > 0) {
                        CinemaChip("${s.label} ($count)", scopeFilter == s, onClick = { scopeFilter = s })
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(top = 12.dp, bottom = BOTTOM_BAR_CLEARANCE),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            if (query.isBlank()) {
                if (recent.isNotEmpty()) {
                    item(key = "recent") {
                        ShelfSection(
                            title = "Recent Searches",
                            actionLabel = "Clear",
                            onAction = { app.prefs.recentSearches = emptyList() },
                        ) {
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                recent.forEach { term ->
                                    CinemaChip(
                                        label = term,
                                        selected = false,
                                        leadingIcon = Icons.Filled.History,
                                        onClick = { query = term },
                                        onLongClick = { app.prefs.recentSearches = recent.filterNot { it == term } },
                                    )
                                }
                            }
                        }
                    }
                }
                if (browseMovies.isNotEmpty()) {
                    item(key = "browseMovies") {
                        ShelfSection("Popular Movies") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(browseMovies, key = { it.id }) { m ->
                                    PosterCard(m.name, listOf(m.posterURL), onClick = { onOpenMovie(m.id) }, subtitle = VODItem.MovieItem(m).year)
                                }
                            }
                        }
                    }
                }
                if (browseShows.isNotEmpty()) {
                    item(key = "browseShows") {
                        ShelfSection("Popular Shows") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(browseShows, key = { it.id }) { s ->
                                    PosterCard(s.name, listOf(s.coverURL), onClick = { onOpenSeries(s.id) }, subtitle = VODItem.SeriesItem(s).year)
                                }
                            }
                        }
                    }
                }
                if (recent.isEmpty() && browseMovies.isEmpty() && browseShows.isEmpty()) {
                    item(key = "hint") {
                        EmptyState("Search Antenna", "Find channels, what's on TV, movies and shows across all your playlists.", scrollable = false)
                    }
                }
            } else if (!searching && !hasResults) {
                item(key = "empty") {
                    EmptyState("No Results", "Nothing matched “${query.trim()}”.", scrollable = false)
                }
            } else {
                if ((scopeFilter == SearchScope.ALL || scopeFilter == SearchScope.CHANNELS) && channels.isNotEmpty()) {
                    item(key = "channels") {
                        ShelfSection("Channels") {
                            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                channels.take(if (scopeFilter == SearchScope.ALL) 6 else 40).forEach { ch ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface1,
                                        border = BorderStroke(0.75.dp, palette.hairline),
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                            .clickable { rememberSearch(); onPlay(PlaybackItem.Live(ch, channels)) },
                                    ) {
                                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(52.dp, 38.dp).clip(RoundedCornerShape(8.dp)).background(palette.surface2), contentAlignment = Alignment.Center) {
                                                if (!ch.logoURL.isNullOrBlank()) {
                                                    AsyncImage(ch.logoURL, null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                                                } else {
                                                    Icon(Icons.Filled.LiveTv, null, tint = palette.inkTertiary, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(ch.displayName, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(ch.number?.let { "Channel $it" } ?: "Live TV", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                            }
                                            CinemaBadge("Live", palette.live)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if ((scopeFilter == SearchScope.ALL || scopeFilter == SearchScope.ON_TV) && onTv.isNotEmpty()) {
                    item(key = "onTv") {
                        ShelfSection("On TV") {
                            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                onTv.take(if (scopeFilter == SearchScope.ALL) 6 else 40).forEach { (ch, prog) ->
                                    val live = prog.isLive(now)
                                    val archived = ch.catchupAvailable(prog, now)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface1,
                                        border = BorderStroke(0.75.dp, palette.hairline),
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                rememberSearch()
                                                if (live) onPlay(PlaybackItem.Live(ch, listOf(ch)))
                                                else if (archived) onPlay(PlaybackItem.Catchup(ch, prog))
                                            },
                                    ) {
                                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(prog.title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${ch.displayName} · ${day(prog.start)}, ${clock(prog.start)}–${clock(prog.end)}",
                                                    style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (live) CinemaBadge("Live", palette.live)
                                            else if (archived) Icon(Icons.Filled.Replay, "Catch-up", tint = palette.accent, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if ((scopeFilter == SearchScope.ALL || scopeFilter == SearchScope.MOVIES) && movies.isNotEmpty()) {
                    item(key = "movies") {
                        ShelfSection("Movies") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(movies, key = { it.id }) { m ->
                                    PosterCard(m.name, listOf(m.posterURL), onClick = { rememberSearch(); onOpenMovie(m.id) }, subtitle = VODItem.MovieItem(m).year)
                                }
                            }
                        }
                    }
                }

                if ((scopeFilter == SearchScope.ALL || scopeFilter == SearchScope.SHOWS) && shows.isNotEmpty()) {
                    item(key = "shows") {
                        ShelfSection("TV Shows") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(shows, key = { it.id }) { s ->
                                    PosterCard(s.name, listOf(s.coverURL), onClick = { rememberSearch(); onOpenSeries(s.id) }, subtitle = VODItem.SeriesItem(s).year)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
