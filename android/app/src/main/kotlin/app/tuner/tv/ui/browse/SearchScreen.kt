package app.tuner.tv.ui.browse

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.tuner.core.models.Channel
import app.tuner.core.models.Movie
import app.tuner.core.models.Program
import app.tuner.core.models.RecentSearches
import app.tuner.core.models.Series
import app.tuner.data.Library
import app.tuner.tv.app
import app.tuner.tv.designsystem.MarqueeButton
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeFieldBox
import app.tuner.tv.designsystem.MarqueeLandscapeCard
import app.tuner.tv.designsystem.MarqueePosterCard
import app.tuner.tv.designsystem.MarqueeShelf
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.PosterGutter
import app.tuner.tv.designsystem.fieldText
import app.tuner.tv.designsystem.pinnedToTop
import app.tuner.tv.ui.BelowTabBar
import app.tuner.tv.ui.ChannelMenu
import app.tuner.tv.ui.LocalTabBar
import app.tuner.player.PlaybackItem
import app.tuner.tv.ui.ShelfPage
import app.tuner.tv.ui.TitleMenu
import app.tuner.tv.ui.TitleRef
import app.tuner.tv.ui.initialFocus
import kotlinx.coroutines.delay

/**
 * Search: channels, what's on TV, movies and shows by name, 300 ms after typing stops. With nothing typed, the recent
 * searches show as buttons. A search is remembered once a result from it is opened or played (as in the Apple apps),
 * and also, unlike them, when typed: on going down to the results, or after a pause with results.
 */
@Composable
fun SearchScreen(onPlay: (PlaybackItem) -> Unit, onOpenMovie: (String) -> Unit, onOpenSeries: (String) -> Unit) {
    val app = LocalContext.current.app
    val focusManager = LocalFocusManager.current
    val bar = LocalTabBar.current
    // Saveable (AppShell keeps each section's state): coming back from a result keeps the search and its results.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val query = field.text
    fun used() { app.prefs.recentSearches = RecentSearches.remember(app.prefs.recentSearches, query) }
    fun typed() { app.prefs.recentSearches = RecentSearches.rememberTyped(app.prefs.recentSearches, query) }
    val play: (PlaybackItem) -> Unit = { used(); onPlay(it) }
    val openMovie: (String) -> Unit = { used(); onOpenMovie(it) }
    val openSeries: (String) -> Unit = { used(); onOpenSeries(it) }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var onTv by remember { mutableStateOf<List<Pair<Channel, Program>>>(emptyList()) }
    var movies by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var shows by remember { mutableStateOf<List<Series>>(emptyList()) }
    // With nothing typed, something to browse instead of an empty page (the Apple TV app's search does the same).
    var channelMenu by remember { mutableStateOf<Channel?>(null) }
    var posterMenu by remember { mutableStateOf<TitleRef?>(null) }
    var browseMovies by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var browseShows by remember { mutableStateOf<List<Series>>(emptyList()) }
    LaunchedEffect(Unit) { browseMovies = app.library.movies(limit = 24); browseShows = app.library.series(limit = 24) }
    LaunchedEffect(query) {
        delay(300)
        if (query.isBlank()) { channels = emptyList(); onTv = emptyList(); movies = emptyList(); shows = emptyList(); return@LaunchedEffect }
        channels = app.library.channels(Library.ChannelScope.All, query, limit = 50)
        val progs = app.library.searchPrograms(query, limit = 40)
        val byKey = if (progs.isEmpty()) emptyMap() else app.library.channels(Library.ChannelScope.All).filter { it.epgKey != null }.associateBy { it.epgKey!! }
        onTv = progs.mapNotNull { p -> byKey[p.epgKey]?.let { it to p } }
        movies = app.library.movies(search = query, limit = 50)
        shows = app.library.series(search = query, limit = 50)
        // Typed and left alone with results: kept too, without opening anything (cancelled by more typing).
        if (channels.isNotEmpty() || onTv.isNotEmpty() || movies.isNotEmpty() || shows.isNotEmpty()) { delay(2500); typed() }
    }
    val posters = @Composable { title: String, movies: List<Movie>, open: (String) -> Unit ->
        MarqueeShelf(title, movies, { it.id }, gutter = PosterGutter) { m ->
            MarqueePosterCard(m.name, m.posterURL, m.year, "Movie", onLongClick = { posterMenu = TitleRef(m.id, m.name, false) }) { open(m.id) }
        }
    }
    val showPosters = @Composable { title: String, shows: List<Series>, open: (String) -> Unit ->
        MarqueeShelf(title, shows, { it.id }, gutter = PosterGutter) { s ->
            MarqueePosterCard(s.name, s.coverURL, s.year, "TV show", onLongClick = { posterMenu = TitleRef(s.id, s.name, true) }) { open(s.id) }
        }
    }
    ShelfPage {
        item(key = "field") {
            var fieldFocused by remember { mutableStateOf(false) }
            // The page's top, tab bar included, shows while typing.
            MarqueeFieldBox(fieldFocused, Modifier.pinnedToTop(BelowTabBar).padding(horizontal = MarqueeDimens.safeX).padding(bottom = MarqueeDimens.space8).width(MarqueeSizes.fieldWidth),
                icon = Icons.Rounded.Search, placeholder = if (field.text.isEmpty()) "Channels, programmes, movies and shows" else null) {
                BasicTextField(field, { field = it }, singleLine = true, textStyle = fieldText(fieldFocused), cursorBrush = SolidColor(fieldText(fieldFocused).color),
                    modifier = Modifier.fillMaxWidth().initialFocus().onFocusChanged { fieldFocused = it.isFocused }
                        // A text field keeps Up and Down for itself: send them to the tab bar and the results.
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) false
                            else if (e.key == Key.DirectionDown) { typed(); focusManager.moveFocus(FocusDirection.Down); true }
                            else if (e.key == Key.DirectionUp) { bar.focus(); true }
                            else false
                        })
            }
        }
        if (query.isBlank()) {
            item(key = "recent") {
                val recent = app.prefs.recentSearches
                // The last button (no text) clears the list.
                MarqueeShelf("Recent searches", if (recent.isEmpty()) emptyList() else recent + "", { it }, gutter = MarqueeDimens.space4) { r ->
                    if (r.isEmpty()) MarqueeButton("Clear", onClick = { app.prefs.recentSearches = emptyList() })
                    else MarqueeButton(r, onClick = { field = TextFieldValue(r, TextRange(r.length)) })
                }
            }
            item(key = "browseMovies") { posters("Recently added movies", browseMovies, onOpenMovie) }
            item(key = "browseShows") { showPosters("Recently added shows", browseShows, onOpenSeries) }
        }
        item(key = "channels") {
            MarqueeShelf("Channels", channels, { it.id }) { ch ->
                MarqueeLandscapeCard(ch.displayName, ch.number?.let { "Channel $it" }, ch.logoURL, fitImage = true, onLongClick = { channelMenu = ch }) { play(PlaybackItem.Live(ch, channels)) }
            }
        }
        item(key = "onTv") {
            MarqueeShelf("On TV", onTv, { "${it.first.id}:${it.second.stableKey}" }) { (ch, p) ->
                MarqueeLandscapeCard(p.title, "${ch.displayName} · ${fmtClock(p.start)}–${fmtClock(p.end)}", p.iconURL ?: ch.logoURL,
                    progress = if (p.isLive()) p.progress().toFloat() else null, watched = false, fitImage = p.iconURL == null, onLongClick = { channelMenu = ch }) {
                    play(PlaybackItem.Live(ch, listOf(ch)))
                }
            }
        }
        item(key = "movies") { posters("Movies", movies, openMovie) }
        item(key = "shows") { showPosters("TV shows", shows, openSeries) }
    }
    posterMenu?.let { ref -> TitleMenu(ref, onOpen = { if (it.isSeries) openSeries(it.id) else openMovie(it.id) }) { posterMenu = null } }
    channelMenu?.let { ch -> ChannelMenu(ch, onWatch = { play(PlaybackItem.Live(ch, listOf(ch))) }) { channelMenu = null } }
}
