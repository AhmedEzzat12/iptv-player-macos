package app.tuner.tv.ui.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import app.tuner.core.metadata.MediaMetadata
import app.tuner.core.metadata.VODRating
import app.tuner.core.models.Category
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.Episode
import app.tuner.core.models.MediaKind
import app.tuner.core.models.Movie
import app.tuner.core.models.Series
import app.tuner.core.models.SmartContinueWatching
import app.tuner.core.models.VODDetails
import app.tuner.core.models.WatchProgress
import app.tuner.data.Change
import app.tuner.tv.app
import app.tuner.tv.designsystem.HeroText
import app.tuner.tv.designsystem.MarqueeButton
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeEmpty
import app.tuner.tv.designsystem.MarqueeHeading
import app.tuner.tv.designsystem.MarqueeHero
import app.tuner.tv.designsystem.MarqueeIconButton
import app.tuner.tv.designsystem.MarqueeLandscapeCard
import app.tuner.tv.designsystem.MarqueeListRow
import app.tuner.tv.designsystem.MarqueePosterCard
import app.tuner.tv.designsystem.MarqueeProgress
import app.tuner.tv.designsystem.MarqueeShelf
import app.tuner.tv.designsystem.MarqueeShelves
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.PosterGutter
import app.tuner.tv.designsystem.pinnedToTop
import app.tuner.tv.designsystem.timeLeft
import app.tuner.tv.ui.FocusBleed
import app.tuner.tv.ui.ItemMenu
import app.tuner.tv.ui.MenuAction
import app.tuner.player.PlaybackItem
import app.tuner.tv.ui.RenameDialog
import app.tuner.tv.ui.TitleMenu
import app.tuner.tv.ui.TitleRef
import app.tuner.tv.ui.bleedStart
import app.tuner.tv.ui.initialFocus
import app.tuner.shared.rememberScreenState
import app.tuner.tv.ui.rememberedFocus
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class GridItem(val id: String, val name: String, val image: String?, val year: String?)

/** Movies or TV shows: a dense category list on the left and a poster grid on the right, paged 120 at a time. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun VodGridScreen(kind: CategoryKind, onOpen: (String) -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    // The category list and the first page of All start from what this page last showed (ScreenMemory).
    var categories by rememberScreenState("vod.${kind.raw}.categories") { emptyList<Category>() }
    var selected by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf(app.screens["vod.${kind.raw}.all"] ?: emptyList<GridItem>()) }
    var revision by remember { mutableStateOf(0) }
    var exhausted by remember { mutableStateOf(false) }
    var menuCategory by remember { mutableStateOf<Category?>(null) }
    var renamingCategory by remember { mutableStateOf<Category?>(null) }
    var posterMenu by remember { mutableStateOf<TitleRef?>(null) }
    // Favourites (a user change) show as their own category, first after All, while there are any of this kind.
    var favoritesRevision by remember { mutableStateOf(0) }
    var hasFavorites by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { app.database.changes.collect { if (it == Change.LIBRARY) revision++ else if (it == Change.USER) favoritesRevision++ } }
    LaunchedEffect(revision) { categories = app.library.categories(kind) }

    suspend fun favorites(): List<GridItem> =
        if (kind == CategoryKind.MOVIE) app.library.favoriteMovies().map { GridItem(it.id, it.name, it.posterURL, it.year) }
        else app.library.favoriteSeries().map { GridItem(it.id, it.name, it.coverURL, it.year) }
    LaunchedEffect(revision, favoritesRevision) {
        hasFavorites = favorites().isNotEmpty()
        if (selected == FAVORITES) items = favorites()
    }

    suspend fun page(offset: Int): List<GridItem> = when {
        selected == FAVORITES -> if (offset == 0) favorites() else emptyList()
        kind == CategoryKind.MOVIE -> app.library.movies(selected, limit = 120, offset = offset).map { GridItem(it.id, it.name, it.posterURL, it.year) }
        else -> app.library.series(selected, limit = 120, offset = offset).map { GridItem(it.id, it.name, it.coverURL, it.year) }
    }

    LaunchedEffect(selected, revision) {
        items = page(0).also { if (selected == null) app.screens["vod.${kind.raw}.all"] = it }
        exhausted = items.size < 120
        // Stalker portals: a category's items load when it's first opened.
        val cat = categories.firstOrNull { it.id == selected }
        if (items.isEmpty() && cat != null) scope.launch { runCatching { app.sync.loadStalkerCategory(cat.sourceId, kind, cat.id) } }
    }

    // Categories in a list on the left (as on Live TV), posters on the right. A row of chips was slow with dozens of
    // categories: one press per chip, and the posters had to be climbed back up one row at a time to reach them. Now
    // moving through the list switches category (after a short pause, so passing through doesn't load each one), Left
    // from the posters' first column comes back to it, and Back from the posters returns to the selected category.
    val listFocus = remember { mutableMapOf<String, FocusRequester>() }
    fun requester(key: String) = listFocus.getOrPut(key) { FocusRequester() }
    var postersHaveFocus by remember { mutableStateOf(false) }
    var focusedCategory by remember { mutableStateOf<String?>(null) }
    var focusedAny by remember { mutableStateOf(false) }
    LaunchedEffect(focusedCategory, focusedAny) {
        if (!focusedAny) return@LaunchedEffect
        delay(350)
        selected = focusedCategory
    }
    BackHandler(enabled = postersHaveFocus) {
        runCatching { requester(selected ?: "").requestFocus() }
    }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    LaunchedEffect(selected) { grid.scrollToItem(0) }
    val itemKind = if (kind == CategoryKind.MOVIE) "Movie" else "TV show"

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space6)) {
            // Entering the list (Left from the posters) lands on the selected category, not on whichever one is
            // level with the poster, which would then switch the category.
            LazyColumn(
                Modifier.width(MarqueeSizes.sideList).fillMaxHeight().bleedStart()
                    .focusProperties { enter = { runCatching { requester(selected ?: "") }.getOrDefault(FocusRequester.Default) } }.focusGroup(),
                verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1),
                contentPadding = PaddingValues(start = FocusBleed, top = MarqueeDimens.space1, bottom = MarqueeDimens.space12),
            ) {
                item(key = "") {
                    MarqueeListRow("All", onClick = { selected = null; focusedAny = false },
                        modifier = Modifier.focusRequester(requester("")).initialFocus()
                            .onFocusChanged { if (it.isFocused) { focusedCategory = null; focusedAny = true } },
                        selected = selected == null, dense = true)
                }
                if (hasFavorites || selected == FAVORITES) item(key = FAVORITES) {
                    MarqueeListRow("Favorites", onClick = { selected = FAVORITES; focusedAny = false },
                        modifier = Modifier.focusRequester(requester(FAVORITES))
                            .onFocusChanged { if (it.isFocused) { focusedCategory = FAVORITES; focusedAny = true } },
                        selected = selected == FAVORITES, dense = true)
                }
                items(categories, key = { it.id }) { c ->
                    MarqueeListRow(c.displayName, onClick = { selected = c.id; focusedAny = false },
                        modifier = Modifier.focusRequester(requester(c.id))
                            .onFocusChanged { if (it.isFocused) { focusedCategory = c.id; focusedAny = true } },
                        selected = selected == c.id, dense = true, onLongClick = { menuCategory = c })
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight().onFocusChanged { postersHaveFocus = it.hasFocus; if (it.hasFocus) focusedAny = false }) {
                if (items.isEmpty()) {
                    MarqueeEmpty(if (categories.isEmpty()) "Add a playlist with movies and shows in Settings." else "Nothing in this category.")
                } else {
                    // Fixed cells: posters keep one size in every category (Adaptive stretched them); four to a row beside
                    // the list.
                    LazyVerticalGrid(
                        GridCells.FixedSize(MarqueeSizes.posterWidth), Modifier.bleedStart().focusRestorer(), state = grid,
                        horizontalArrangement = Arrangement.spacedBy(PosterGutter),
                        verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space4),
                        contentPadding = PaddingValues(top = MarqueeDimens.space3, start = FocusBleed, bottom = MarqueeDimens.space12, end = MarqueeDimens.space1),
                    ) {
                        itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
                            Box(Modifier.rememberedFocus(item.id)) {
                                MarqueePosterCard(item.name, item.image, item.year, itemKind,
                                    onLongClick = { posterMenu = TitleRef(item.id, item.name, kind == CategoryKind.SERIES) }) { onOpen(item.id) }
                            }
                            if (index == items.size - 1 && !exhausted) LaunchedEffect(items.size) {
                                val more = page(items.size)
                                exhausted = more.size < 120
                                items = items + more
                            }
                        }
                    }
                }
            }
        }

        posterMenu?.let { ref -> TitleMenu(ref, onOpen = { onOpen(it.id) }) { posterMenu = null } }
        menuCategory?.let { cat ->
            ItemMenu(cat.displayName, listOf(
                MenuAction("Rename…") { renamingCategory = cat },
                MenuAction("Hide category") { scope.launch { app.library.setCategoryHidden(cat.id, true); if (selected == cat.id) selected = null } },
            )) { menuCategory = null }
        }
        renamingCategory?.let { cat ->
            RenameDialog("Rename category", cat.alias ?: "", cat.name, onSave = { scope.launch { app.library.renameCategory(cat.id, it) } }) { renamingCategory = null }
        }
    }
}

/** The Favorites entry in the Movies / TV Shows category list (not a provider category id). */
private const val FAVORITES = "__favorites"

/**
 * Movie and show pages: the hero block with the page's title, then what follows (seasons and episodes, credits), which
 * peeks in at the bottom. Focus back in the hero scrolls back to the top.
 */
@Composable
private fun DetailPage(key: String, backdrop: String?, poster: String?, hero: @Composable ColumnScope.() -> Unit, more: LazyListScope.() -> Unit) {
    MarqueeShelves(top = 0.dp) {
        item(key = "hero") { MarqueeHero(key, backdrop, poster, Modifier.pinnedToTop(0.dp).padding(bottom = MarqueeDimens.space5), content = hero) }
        more()
    }
}

@Composable
private fun DetailText(kind: String, title: String, meta: MediaMetadata?, details: String, plot: String?) =
    HeroText(kind, title, meta?.logoURL, details, plot, MarqueeTheme.type.title1, MarqueeSizes.detailTextWidth, synopsisLines = 3)

/** Cast and director (names only: providers send no photos). One line each, so a movie's fit on the screen with its hero. */
private fun LazyListScope.credits(cast: String?, director: String?) {
    if (cast.isNullOrBlank() && director.isNullOrBlank()) return
    item(key = "credits") {
        Column(Modifier.padding(horizontal = MarqueeDimens.safeX), Arrangement.spacedBy(MarqueeDimens.space1)) {
            if (!cast.isNullOrBlank()) Credit("Starring", cast)
            if (!director.isNullOrBlank()) Credit("Director", director)
        }
    }
}

@Composable
private fun Credit(role: String, names: String) {
    Row {
        Text(role, Modifier.width(MarqueeSizes.creditRole), MarqueeTheme.colors.inkSubtle, style = MarqueeTheme.type.callout)
        // Cut to about what the line shows: laying out a whole provider cast list cost 2–3 ms on the TV.
        Text(names.take(160), color = MarqueeTheme.colors.inkMuted, style = MarqueeTheme.type.callout, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun MovieDetailScreen(id: String, onPlay: (PlaybackItem) -> Unit) {
    val app = LocalContext.current.app
    var movie by remember { mutableStateOf<Movie?>(null) }
    var meta by remember { mutableStateOf<MediaMetadata?>(null) }
    var progress by remember { mutableStateOf<WatchProgress?>(null) }
    var revision by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { app.database.changes.collect { if (it != Change.GUIDE) revision++ } }
    var favorite by remember { mutableStateOf(false) }
    LaunchedEffect(id, revision) { progress = app.library.progress(id); favorite = app.library.isVodFavorite(id) }
    LaunchedEffect(id) {
        val m = app.library.movie(id) ?: return@LaunchedEffect
        fun merged(d: VODDetails?) = if (d == null) m else m.copy(backdropURL = d.backdropURL?.ifEmpty { null } ?: m.backdropURL, plot = d.plot ?: m.plot,
            cast = d.cast ?: m.cast, director = d.director ?: m.director, genre = d.genre ?: m.genre,
            containerExtension = d.containerExtension ?: m.containerExtension, durationSeconds = d.durationSeconds ?: m.durationSeconds)
        // Provider details and online metadata come in together (see `loadTogether`).
        loadTogether({ app.sync.movieDetails(m) }, { runCatching { app.metadata.metadata(m) }.getOrNull() },
            early = { movie = m }) { d, md -> movie = merged(d); meta = md }
    }
    // Nothing drawn until the library answers (a frame or two): a "Loading…" placeholder flashed on every open.
    val m = movie ?: return
    val details = listOfNotNull(m.year ?: meta?.year, m.durationSeconds?.takeIf { it > 0 }?.let { "${(it / 60).coerceAtLeast(1)} min" } ?: meta?.runtimeMinutes?.let { "$it min" },
        VODRating.of(m.rating, meta)?.text, m.genre ?: meta?.genres?.joinToString(", ")).joinToString(" · ")
    DetailPage(m.id, meta?.backdropURL ?: m.backdropURL, m.posterURL ?: meta?.posterURL, hero = {
        DetailText("Movie", m.name, meta, details, meta?.overview ?: m.plot)
        val p = progress
        val resumable = p != null && !p.completed && p.position > 10
        Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4), verticalAlignment = Alignment.CenterVertically) {
            MarqueeButton(if (resumable) "Resume" else "Play", icon = Icons.Rounded.PlayArrow,
                onClick = { onPlay(PlaybackItem.MovieItem(m, if (resumable) p!!.position else null)) }, modifier = Modifier.rememberedFocus("play").initialFocus(m.id))
            if (resumable) MarqueeButton("Play from start", icon = Icons.Rounded.Replay, onClick = { onPlay(PlaybackItem.MovieItem(m, null)) }, modifier = Modifier.rememberedFocus("restart"))
            FavoriteButton(favorite) { val on = !favorite; favorite = on; app.scope.launch { app.library.setVodFavorite(m.id, isSeries = false, favorite = on) } }
            // How far in, beside Resume.
            if (resumable && p!!.duration > 0) Column(Modifier.width(MarqueeSizes.resumeBar), Arrangement.spacedBy(MarqueeDimens.space2)) {
                MarqueeProgress(p.fraction.toFloat())
                Text(timeLeft(p.duration - p.position), style = MarqueeTheme.type.caption)
            }
        }
    }) {
        credits(m.cast, m.director)
    }
}

@Composable
fun SeriesDetailScreen(id: String, onPlay: (PlaybackItem) -> Unit) {
    val app = LocalContext.current.app
    var series by remember { mutableStateOf<Series?>(null) }
    var meta by remember { mutableStateOf<MediaMetadata?>(null) }
    var episodes by remember { mutableStateOf<List<Episode>>(emptyList()) }
    var progress by remember { mutableStateOf<Map<String, WatchProgress>>(emptyMap()) }
    var season by remember { mutableStateOf<Int?>(null) }
    var revision by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { app.database.changes.collect { if (it != Change.GUIDE) revision++ } }
    var favorite by remember { mutableStateOf(false) }
    LaunchedEffect(id, revision) { progress = app.library.progress(id, forSeries = true); favorite = app.library.isVodFavorite(id) }
    LaunchedEffect(id) {
        val s = app.library.seriesItem(id) ?: return@LaunchedEffect
        val stored = app.library.episodes(id)
        series = s; episodes = stored
        loadTogether({ app.sync.episodes(s) }, { runCatching { app.metadata.metadata(s) }.getOrNull() }) { fetched, md ->
            if (fetched != stored) episodes = fetched
            meta = md
        }
    }
    val s = series ?: return
    val seasons = episodes.map { it.season }.distinct().sortedWith(compareBy { if (it == 0) Int.MAX_VALUE else it })
    // The episode to offer: SmartContinueWatching's choice for this show, else the first.
    val next = remember(episodes, progress) {
        SmartContinueWatching.rank(progress.values.toList(), mapOf(s.id to episodes), java.time.Instant.now(), 1).firstOrNull()
    }
    val resume = (next as? SmartContinueWatching.Entry.Resume)?.progress?.let { p -> episodes.firstOrNull { it.id == p.mediaId }?.let { it to p.position } }
    val upNext = (next as? SmartContinueWatching.Entry.NextEpisode)?.episode?.let { e -> episodes.firstOrNull { it.id == e.id } }
    val shown = season ?: resume?.first?.season ?: upNext?.season ?: seasons.firstOrNull()
    val details = listOfNotNull(s.year ?: meta?.year, VODRating.of(s.rating, meta)?.text,
        s.genre ?: meta?.genres?.joinToString(", "), if (seasons.isNotEmpty()) seasons.count { it > 0 }.let { n -> if (n == 1) "1 season" else "$n seasons" } else null).joinToString(" · ")

    val scope = rememberCoroutineScope()
    // The episode whose long-press menu is open.
    var episodeMenu by remember { mutableStateOf<Episode?>(null) }
    DetailPage(s.id, meta?.backdropURL ?: s.backdropURL, s.coverURL ?: meta?.posterURL, hero = {
        DetailText("TV show", s.name, meta, details, meta?.overview ?: s.plot)
        if (episodes.isNotEmpty()) {
            val primary = resume ?: upNext?.let { it to null } ?: (episodes.first { it.season == seasons.first() } to null)
            val label = when {
                resume != null -> "Resume S${resume.first.season}, E${resume.first.number}"
                upNext != null -> "Play S${upNext.season}, E${upNext.number}"
                else -> "Play S${primary.first.season}, E${primary.first.number}"
            }
            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4), modifier = Modifier.focusGroup()) {
                MarqueeButton(label, icon = Icons.Rounded.PlayArrow, onClick = { onPlay(PlaybackItem.EpisodeItem(primary.first, s, episodes, primary.second)) },
                    modifier = Modifier.rememberedFocus("play").initialFocus(s.id))
                if (resume != null) {
                    MarqueeButton("Play from start", icon = Icons.Rounded.Replay, onClick = { onPlay(PlaybackItem.EpisodeItem(resume.first, s, episodes, null)) }, modifier = Modifier.rememberedFocus("restart"))
                }
                FavoriteButton(favorite) { val on = !favorite; favorite = on; app.scope.launch { app.library.setVodFavorite(s.id, isSeries = true, favorite = on) } }
            }
        } else {
            Text("Loading episodes…", style = MarqueeTheme.type.body)
        }
    }) {
        val list = episodes.filter { it.season == shown }
        // Seasons and their episodes are one block: focus in either brings both into view.
        if (list.isNotEmpty()) item(key = "episodes") {
            Column(Modifier.pinnedToTop()) {
                val count = if (list.size == 1) "1 episode" else "${list.size} episodes"
                if (seasons.size > 1) MarqueeShelf(null, seasons, { "$it" }, gutter = MarqueeDimens.space4, memoryKey = "season") { n ->
                    MarqueeButton(if (n == 0) "Specials" else "Season $n", onClick = { season = n }, selected = n == shown)
                } else MarqueeHeading("Episodes", Modifier.padding(start = MarqueeDimens.safeX, bottom = MarqueeDimens.space6), count)
                MarqueeShelf(null, list, { it.id }, memoryKey = "episode") { e ->
                    val p = progress[e.id]
                    val watching = p?.takeIf { !it.completed && it.position > 10 }
                    val minutes = e.durationSeconds?.takeIf { it > 0 }?.let { "${(it / 60).coerceAtLeast(1)} min" }
                    MarqueeLandscapeCard("${e.number}. ${e.title}",
                        listOfNotNull(if (p?.completed == true) "Watched" else if (watching != null && watching.duration > 0) timeLeft(watching.duration - watching.position) else minutes, e.airDate?.take(10)?.ifEmpty { null }).joinToString(" · "),
                        e.imageURL ?: meta?.episode(e.season, e.number)?.stillURL, progress = watching?.fraction?.toFloat(), badge = if (e.id == upNext?.id) "Up next" else null,
                        detail = (e.plot?.takeIf { it.isNotBlank() } ?: meta?.episode(e.season, e.number)?.overview)?.take(200),
                        onLongClick = { episodeMenu = e }) { onPlay(PlaybackItem.EpisodeItem(e, s, episodes, watching?.position)) }
                }
            }
        }
        credits(s.cast, s.director)
    }
    episodeMenu?.let { e ->
        val p = progress[e.id]
        val inProgress = p != null && !p.completed && p.position > 10
        val watched = p?.completed == true
        // A record to mark: the episode's own, else a new one like the player saves (SeriesDetailView's setWatched).
        val record = p ?: WatchProgress(e.id, MediaKind.EPISODE, e.sourceId, seriesId = s.id, title = s.name,
            subtitle = "S${e.season}, E${e.number} · ${e.title}", posterURL = e.imageURL ?: s.backdropURL ?: s.coverURL,
            position = 0.0, duration = (e.durationSeconds ?: 0).toDouble())
        ItemMenu("S${e.season}, E${e.number} · ${e.title}", listOfNotNull(
            MenuAction(if (inProgress) "Resume" else "Play") { onPlay(PlaybackItem.EpisodeItem(e, s, episodes, if (inProgress) p!!.position else null)) },
            if (inProgress) MenuAction("Play from start") { onPlay(PlaybackItem.EpisodeItem(e, s, episodes, null)) } else null,
            MenuAction(if (watched) "Mark as unwatched" else "Mark as watched") { scope.launch { app.library.markWatched(record, watched = !watched) } },
        )) { episodeMenu = null }
    }
}

/**
 * Runs a title page's two slower lookups (provider details or episodes, and online metadata) at the same time and
 * applies both in one update. One after the other, each recomposed the page, and the backdrop often changed twice
 * (provider's, then the online one), each change redrawing the full-screen artwork layer: the slow frames when a page
 * opened. If they take longer than a moment, `early` shows what the library has meanwhile.
 */
private suspend fun <A, B> loadTogether(first: suspend () -> A, second: suspend () -> B, early: () -> Unit = {}, apply: (A, B) -> Unit) =
    kotlinx.coroutines.coroutineScope {
        val a = async { first() }
        val b = async { second() }
        if (kotlinx.coroutines.withTimeoutOrNull(QUICK_LOOKUP_MS) { a.await(); b.await() } == null) early()
        apply(a.await(), b.await())
    }

/** How long a title page waits for its lookups before showing what the library has (cached lookups take far less). */
private const val QUICK_LOOKUP_MS = 300L

/** The heart beside Play on movie and show pages (MovieDetailView's favourite button): filled when it's a favourite. */
@Composable
private fun FavoriteButton(favorite: Boolean, onToggle: () -> Unit) {
    MarqueeIconButton(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (favorite) "Remove from favorites" else "Add to favorites",
        onClick = onToggle, modifier = Modifier.rememberedFocus("favorite"))
}
