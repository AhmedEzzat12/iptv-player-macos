package app.tuner.tv.ui.browse

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import app.tuner.core.metadata.MediaMetadata
import app.tuner.core.models.Channel
import app.tuner.core.models.ContinueWatchingItem
import app.tuner.core.models.MediaKind
import app.tuner.core.models.Movie
import app.tuner.core.models.Program
import app.tuner.core.models.Series
import app.tuner.core.models.SmartContinueWatching
import app.tuner.core.models.VODFormat
import app.tuner.core.models.VODItem
import app.tuner.core.models.WatchProgress
import app.tuner.data.Change
import app.tuner.data.Library
import app.tuner.data.VODSort
import app.tuner.tv.TunerApplication
import app.tuner.tv.app
import app.tuner.tv.designsystem.BadgeStyle
import app.tuner.tv.designsystem.HeroDots
import app.tuner.tv.designsystem.HeroText
import app.tuner.tv.designsystem.MarqueeButton
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeEmpty
import app.tuner.tv.designsystem.MarqueeHero
import app.tuner.tv.designsystem.MarqueeLandscapeCard
import app.tuner.tv.designsystem.MarqueeMotion
import app.tuner.tv.designsystem.MarqueePosterCard
import app.tuner.tv.designsystem.MarqueeShelf
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.PosterGutter
import app.tuner.tv.designsystem.pinnedToTop
import app.tuner.tv.designsystem.timeLeft
import app.tuner.tv.ui.BelowTabBar
import app.tuner.tv.ui.ChannelMenu
import app.tuner.tv.ui.ItemMenu
import app.tuner.tv.ui.MenuAction
import app.tuner.player.PlaybackItem
import app.tuner.tv.ui.ShelfPage
import app.tuner.tv.ui.TitleMenu
import app.tuner.tv.ui.TitleRef
import app.tuner.tv.ui.initialFocus
import app.tuner.shared.rememberScreenState
import app.tuner.tv.ui.rememberedFocus
import java.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A favourite (or recently watched) channel with what's on it now, for the On Now row. */
internal data class OnNow(val channel: Channel, val program: Program?)

/**
 * Home: a hero rotating through recently added movies and shows (title, details, Play and More info over its artwork),
 * then a shelf for each of: Continue watching (plays directly), On now (favourite channels with the programme on), recently added movies and
 * shows, top rated, and favourites. Rows follow HomeView.swift; each is hidden when empty.
 */
@Composable
fun HomeScreen(onPlay: (PlaybackItem) -> Unit, onOpenMovie: (String) -> Unit, onOpenSeries: (String) -> Unit, onAddPlaylist: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    // Each starts from what Home last showed (ScreenMemory), so coming back draws the page at once.
    var cw by rememberScreenState("home.cw") { emptyList<ContinueWatchingItem>() }
    var onNow by rememberScreenState("home.onNow") { emptyList<OnNow>() }
    var onNowFavorites by rememberScreenState("home.onNowFavorites") { true }
    var movies by rememberScreenState("home.movies") { emptyList<Movie>() }
    var shows by rememberScreenState("home.shows") { emptyList<Series>() }
    var topRated by rememberScreenState("home.topRated") { emptyList<VODItem>() }
    var hero by rememberScreenState("home.hero") { emptyList<VODItem>() }
    var loaded by rememberScreenState("home.loaded") { false }
    var hasSources by remember { mutableStateOf(true) }
    // The Continue Watching card whose long-press menu is open.
    var cwMenu by remember { mutableStateOf<ContinueWatchingItem?>(null) }
    var channelMenu by remember { mutableStateOf<Channel?>(null) }
    var posterMenu by remember { mutableStateOf<TitleRef?>(null) }
    var favorites by rememberScreenState("home.favorites") { emptyList<VODItem>() }
    var revision by remember { mutableIntStateOf(0) }
    var guideRevision by remember { mutableIntStateOf(0) }
    // Provider details and online metadata for the hero titles, fetched once per title while the app runs (they were
    // fetched again on every visit to Home, so the hero's artwork arrived late each time).
    val heroDetails = remember { app.screens.getOrPut("home.heroDetails") { mutableStateMapOf<String, VODItem>() } }
    val heroMeta = remember { app.screens.getOrPut("home.heroMeta") { mutableStateMapOf<String, MediaMetadata?>() } }

    LaunchedEffect(Unit) { app.database.changes.collect { if (it == Change.GUIDE) guideRevision++ else revision++ } }
    LaunchedEffect(revision) {
        hasSources = app.library.sources().isNotEmpty()
        cw = app.library.continueWatching()
        movies = app.library.movies(limit = 24)
        shows = app.library.series(limit = 24)
        val rated = app.library.movies(sort = VODSort.RATING, limit = 20).map { VODItem.MovieItem(it) } +
            app.library.series(sort = VODSort.RATING, limit = 20).map { VODItem.SeriesItem(it) }
        topRated = rated.filter { it.rating != null }.sortedByDescending { it.rating }.take(20)
        hero = VODItem.heroPicks(movies, shows)
        favorites = app.library.favoriteTitles()
        loaded = true
    }
    // The guide changes every few minutes; only On Now follows it (the rest of Home doesn't reload for it).
    LaunchedEffect(revision, guideRevision) {
        val favorites = app.library.channels(Library.ChannelScope.Favorites, limit = 20)
        onNowFavorites = favorites.isNotEmpty()
        val channels = favorites.ifEmpty { app.library.channels(Library.ChannelScope.Recent, limit = 20) }
        val now = Instant.now()
        val programs = channels.mapNotNull { it.epgKey }.takeIf { it.isNotEmpty() }?.let { app.library.programs(it, now, now.plusSeconds(60)) }.orEmpty()
        onNow = channels.map { ch -> OnNow(ch, ch.epgKey?.let { programs[it] }?.firstOrNull { it.isLive(now) }) }
    }
    LaunchedEffect(hero.map { it.id }) { enrichHero(app, hero, heroDetails, heroMeta) }

    if (!hasSources) {
        LaunchedEffect(Unit) { onAddPlaylist() }
        return MarqueeEmpty("Add a playlist to get started.")
    }
    if (!loaded) return

    val heroItems = hero.take(HERO_ITEMS).map { heroDetails[it.id] ?: it }
    val list = rememberLazyListState()
    var index by rememberSaveable { mutableIntStateOf(0) }
    var heroFocused by remember { mutableStateOf(false) }
    val current = heroItems.getOrNull(index.coerceAtMost(heroItems.lastIndex.coerceAtLeast(0)))
    val atTop by remember { derivedStateOf { list.firstVisibleItemIndex == 0 } }

    // The hero moves on by itself only while nobody is using it, and never with Reduce Motion on.
    val rotates = heroItems.size > 1 && !heroFocused && atTop && !MarqueeTheme.motion.reduced
    LaunchedEffect(index, rotates) {
        if (!rotates) return@LaunchedEffect
        delay(MarqueeMotion.HERO_ADVANCE_MS)
        index = (index + 1) % heroItems.size
    }

    fun open(t: VODItem) = if (t.isMovie) onOpenMovie(t.mediaId) else onOpenSeries(t.mediaId)
    val titles = @Composable { heading: String, items: List<VODItem>, focusFirst: Boolean, meta: (VODItem) -> String? ->
        MarqueeShelf(heading, items, { it.id }, gutter = PosterGutter, focusFirst = focusFirst) { t ->
            MarqueePosterCard(t.title, t.posterURL, meta(t), if (t.isMovie) "Movie" else "TV show",
                onLongClick = { posterMenu = TitleRef(t.mediaId, t.title, !t.isMovie) }) { open(t) }
        }
    }
    ShelfPage(list, top = if (current != null) 0.dp else BelowTabBar) {
        if (current != null) item(key = "hero") {
            val meta = heroMeta[current.id]
            MarqueeHero(current.id, meta?.backdropURL ?: current.backdropURL, current.posterURL ?: meta?.posterURL,
                Modifier.pinnedToTop(0.dp).padding(bottom = MarqueeDimens.space6).onFocusChanged { heroFocused = it.hasFocus },
                overlay = { if (heroItems.size > 1) HeroDots(heroItems.size, index) }) {
                val details = current.metadataLine.ifEmpty { meta?.let { m -> listOfNotNull(m.year, m.genres.take(2).joinToString(", ").ifEmpty { null }).joinToString(" · ") }.orEmpty() }
                HeroText(current.kindLabel, current.title, meta?.logoURL, details, current.plot ?: meta?.overview)
                HeroActions(onPlay = { scope.launch { playTitle(app, current, onPlay) } }, onMore = { open(current) },
                    onNext = { if (heroItems.size > 1) index = (index + 1) % heroItems.size })
            }
        }
        item(key = "cw") {
            MarqueeShelf("Continue watching", cw, { it.id }, focusFirst = current == null) { item ->
                val p = item.progress
                val resume = item is ContinueWatchingItem.Resume
                MarqueeLandscapeCard(p.title, listOfNotNull(p.subtitle, if (resume && p.duration > 0) timeLeft(p.duration - p.position) else null).joinToString(" · "), p.posterURL,
                    progress = if (resume) p.fraction.toFloat() else null, badge = if (resume) null else "Up next",
                    onLongClick = { cwMenu = item }) { scope.launch { playContinue(app, item, onPlay) } }
            }
        }
        item(key = "onNow") {
            MarqueeShelf("On now", onNow, { it.channel.id }, note = if (onNowFavorites) "Favorites" else "Recently watched", focusFirst = current == null && cw.isEmpty()) { (ch, program) ->
                MarqueeLandscapeCard(program?.title ?: ch.displayName,
                    if (program != null) "${ch.displayName} · ${fmtClock(program.start)}–${fmtClock(program.end)}" else ch.number?.let { "Channel $it" },
                    program?.iconURL ?: ch.logoURL, progress = program?.progress()?.toFloat(), watched = false, fitImage = program?.iconURL == null,
                    badge = "Live", badgeStyle = BadgeStyle.LIVE, onLongClick = { channelMenu = ch }) {
                    onPlay(PlaybackItem.Live(ch, onNow.map { it.channel }))
                }
            }
        }
        item(key = "movies") { titles("Recently added movies", movies.map { VODItem.MovieItem(it) }, current == null && cw.isEmpty() && onNow.isEmpty()) { (it as VODItem.MovieItem).movie.year } }
        item(key = "shows") { titles("Recently added shows", shows.map { VODItem.SeriesItem(it) }, false) { (it as VODItem.SeriesItem).series.year } }
        item(key = "top") { titles("Top rated", topRated, false) { t -> t.rating?.let { "★ ${VODFormat.rating(it)}" } } }
        item(key = "favorites") { titles("Your favorites", favorites, false) { it.year } }
    }
    posterMenu?.let { ref -> TitleMenu(ref, onOpen = { if (it.isSeries) onOpenSeries(it.id) else onOpenMovie(it.id) }) { posterMenu = null } }
    channelMenu?.let { ch -> ChannelMenu(ch, onWatch = { onPlay(PlaybackItem.Live(ch, onNow.map { it.channel })) }) { channelMenu = null } }
    cwMenu?.let { item -> ContinueWatchingMenu(item, onDismiss = { cwMenu = null },
        onPlay = { scope.launch { playContinue(app, item, onPlay) } },
        onGoTo = { p -> if (p.kind == MediaKind.MOVIE) onOpenMovie(p.mediaId) else p.seriesId?.let(onOpenSeries) },
        onWatched = { p -> scope.launch { app.library.markWatched(p, watched = true) } },
        onRemove = { scope.launch {
            when (item) {
                is ContinueWatchingItem.Resume -> app.library.deleteProgress(item.progress.mediaId)
                // A not-started record of the next episode is newer than the finished one, so the show leaves the row.
                is ContinueWatchingItem.NextEpisode -> app.library.markWatched(item.progress, watched = false)
            }
        } }) }
}

/** The design system's limit for the hero. */
private const val HERO_ITEMS = 5

/** Play (the page's initial focus) and More info; Right from More info shows the next title. */
@Composable
private fun HeroActions(onPlay: () -> Unit, onMore: () -> Unit, onNext: () -> Unit) {
    var tookFocus by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.focusGroup(), horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
        MarqueeButton("Play", icon = Icons.Rounded.PlayArrow, onClick = onPlay,
            modifier = Modifier.rememberedFocus("hero/play").then(if (!tookFocus) Modifier.initialFocus().onFocusChanged { if (it.hasFocus) tookFocus = true } else Modifier))
        MarqueeButton("More info", icon = Icons.Rounded.Info, onClick = onMore, modifier = Modifier.rememberedFocus("hero/more").onPreviewKeyEvent {
            if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight) { onNext(); true } else false
        })
    }
}

/**
 * Hero titles without a backdrop or plot get the provider's details (Xtream `get_vod_info`), and every title its
 * online metadata (logo, fan art), side by side; each fades in as it arrives (HomeView.enrichHero/loadHeroMetadata).
 */
private suspend fun enrichHero(app: TunerApplication, hero: List<VODItem>, details: MutableMap<String, VODItem>, meta: MutableMap<String, MediaMetadata?>) = coroutineScope {
    hero.map { item ->
        async {
            if (item is VODItem.MovieItem && item.id !in details && (item.backdropURL == null || item.plot == null)) {
                val m = item.movie
                runCatching { app.sync.movieDetails(m) }.getOrNull()?.let { d ->
                    details[item.id] = VODItem.MovieItem(m.copy(backdropURL = d.backdropURL?.ifEmpty { null } ?: m.backdropURL,
                        posterURL = d.posterURL?.ifEmpty { null } ?: m.posterURL, plot = d.plot?.ifEmpty { null } ?: m.plot,
                        genre = d.genre?.ifEmpty { null } ?: m.genre, rating = d.rating?.takeIf { it > 0 } ?: m.rating,
                        releaseDate = d.releaseDate?.ifEmpty { null } ?: m.releaseDate))
                }
            }
            if (item.id !in meta) meta[item.id] = runCatching {
                when (item) { is VODItem.MovieItem -> app.metadata.metadata(item.movie); is VODItem.SeriesItem -> app.metadata.metadata(item.series) }
            }.getOrNull()
        }
    }.awaitAll()
}

/** Play from the hero: a movie resumes where it was left; a show plays the episode its page would offer first. */
private suspend fun playTitle(app: TunerApplication, item: VODItem, onPlay: (PlaybackItem) -> Unit) {
    when (item) {
        is VODItem.MovieItem -> {
            val p = app.library.progress(item.movie.id)
            onPlay(PlaybackItem.MovieItem(item.movie, p?.takeIf { !it.completed && it.position > 10 }?.position))
        }
        is VODItem.SeriesItem -> {
            val s = item.series
            val episodes = app.library.episodes(s.id).ifEmpty { runCatching { app.sync.episodes(s) }.getOrDefault(emptyList()) }
            if (episodes.isEmpty()) return
            val progress = app.library.progress(s.id, forSeries = true)
            when (val next = SmartContinueWatching.rank(progress.values.toList(), mapOf(s.id to episodes), Instant.now(), 1).firstOrNull()) {
                is SmartContinueWatching.Entry.Resume -> episodes.firstOrNull { it.id == next.progress.mediaId }?.let { onPlay(PlaybackItem.EpisodeItem(it, s, episodes, next.progress.position)) }
                is SmartContinueWatching.Entry.NextEpisode -> episodes.firstOrNull { it.id == next.episode.id }?.let { onPlay(PlaybackItem.EpisodeItem(it, s, episodes)) }
                null -> {
                    val first = episodes.minWith(compareBy({ if (it.season == 0) Int.MAX_VALUE else it.season }, { it.number }))
                    onPlay(PlaybackItem.EpisodeItem(first, s, episodes))
                }
            }
        }
    }
}

/**
 * Long-press on a Continue Watching card (HomeView's context menu): play it, go to its movie or show page, mark it
 * watched, or take it out of the row.
 */
@Composable
private fun ContinueWatchingMenu(item: ContinueWatchingItem, onDismiss: () -> Unit, onPlay: () -> Unit, onGoTo: (WatchProgress) -> Unit,
                                 onWatched: (WatchProgress) -> Unit, onRemove: () -> Unit) {
    val p = item.progress
    val play = when (item) {
        is ContinueWatchingItem.Resume -> "Resume"
        is ContinueWatchingItem.NextEpisode -> "Play S${item.episode.season}, E${item.episode.number}"
    }
    ItemMenu(listOfNotNull(p.title, p.subtitle).joinToString(" · "), listOf(
        MenuAction(play, onPlay),
        MenuAction(if (p.kind == MediaKind.MOVIE) "Go to movie" else "Go to show") { onGoTo(p) },
        MenuAction("Mark as watched") { onWatched(p) },
        MenuAction("Remove from row", onRemove),
    ), onDismiss)
}

/** Continue Watching plays directly: a resume point resumes, a next episode starts from the beginning. */
private suspend fun playContinue(app: TunerApplication, item: ContinueWatchingItem, onPlay: (PlaybackItem) -> Unit) {
    val p = item.progress
    if (p.kind == MediaKind.MOVIE) {
        app.library.movie(p.mediaId)?.let { onPlay(PlaybackItem.MovieItem(it, p.position.takeIf { pos -> pos > 10 })) }
    } else {
        val series = p.seriesId?.let { app.library.seriesItem(it) } ?: return
        val episodes = app.library.episodes(series.id)
        val episode = (item as? ContinueWatchingItem.NextEpisode)?.episode?.let { e -> episodes.firstOrNull { it.id == e.id } }
            ?: episodes.firstOrNull { it.id == p.mediaId } ?: return
        onPlay(PlaybackItem.EpisodeItem(episode, series, episodes, if (item is ContinueWatchingItem.Resume) p.position else null))
    }
}
