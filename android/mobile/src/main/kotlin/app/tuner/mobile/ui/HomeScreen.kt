package app.tuner.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tuner.core.metadata.MediaMetadata
import app.tuner.core.metadata.VODRating
import app.tuner.core.models.Channel
import app.tuner.core.models.ContinueWatchingItem
import app.tuner.core.models.MediaKind
import app.tuner.core.models.Movie
import app.tuner.core.models.Program
import app.tuner.core.models.Series
import app.tuner.core.models.SmartContinueWatching
import app.tuner.core.models.Source
import app.tuner.core.models.VODFormat
import app.tuner.core.models.VODItem
import app.tuner.core.models.WatchProgress
import app.tuner.data.Change
import app.tuner.data.Library
import app.tuner.data.VODSort
import app.tuner.mobile.MobileApplication
import app.tuner.mobile.R
import app.tuner.mobile.app
import app.tuner.player.PlaybackItem
import app.tuner.shared.rememberScreenState
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

private data class HomeOnNow(val channel: Channel, val program: Program?)

/**
 * Redesigned artwork-first Home (HOM-1…HOM-9): swipeable full-bleed hero carousel driving the ambient wash behind
 * every shelf, followed by Continue Watching, Up Next, On Now, Recently Added, Top Rated, and Your Favorites.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    isPlayerOpen: Boolean,
    onOpenSettings: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onAddPlaylist: (Source.Kind) -> Unit,
    onOpenLive: () -> Unit,
    onOpenMovie: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onPlay: (PlaybackItem) -> Unit,
) {
    val context = LocalContext.current
    val app = context.app
    val palette = AntennaPalette.colors
    val scope = rememberCoroutineScope()
    val sources by rememberSources()
    val syncProgress by app.sync.progress.collectAsState()

    var cwAll by rememberScreenState("home.cw") { emptyList<ContinueWatchingItem>() }
    var onNow by rememberScreenState("home.onNow") { emptyList<HomeOnNow>() }
    var onNowFavorites by rememberScreenState("home.onNowFavorites") { true }
    var movies by rememberScreenState("home.movies") { emptyList<Movie>() }
    var shows by rememberScreenState("home.shows") { emptyList<Series>() }
    var topRated by rememberScreenState("home.topRated") { emptyList<VODItem>() }
    var hero by rememberScreenState("home.hero") { emptyList<VODItem>() }
    var favorites by rememberScreenState("home.favorites") { emptyList<VODItem>() }
    var favoriteIds by rememberScreenState("home.favoriteIds") { emptySet<String>() }
    var loaded by rememberScreenState("home.loaded") { false }
    var refreshing by remember { mutableStateOf(false) }

    var cwMenu by remember { mutableStateOf<ContinueWatchingItem?>(null) }
    var channelMenu by remember { mutableStateOf<Channel?>(null) }
    var posterMenu by remember { mutableStateOf<VODItem?>(null) }

    var revision by remember { mutableIntStateOf(0) }
    var guideRevision by remember { mutableIntStateOf(0) }

    val heroDetails = remember { app.screens.getOrPut("home.heroDetails") { mutableStateMapOf<String, VODItem>() } }
    val heroMeta = remember { app.screens.getOrPut("home.heroMeta") { mutableStateMapOf<String, MediaMetadata?>() } }
    val now by produceState(Instant.now()) { while (true) { delay(60_000); value = Instant.now() } }

    LaunchedEffect(Unit) {
        app.database.changes.collect { if (it == Change.GUIDE) guideRevision++ else revision++ }
    }
    LaunchedEffect(revision) {
        cwAll = app.library.continueWatching(20)
        movies = app.library.movies(limit = 24)
        shows = app.library.series(limit = 24)
        val rated = app.library.movies(sort = VODSort.RATING, limit = 20).map { VODItem.MovieItem(it) } +
            app.library.series(sort = VODSort.RATING, limit = 20).map { VODItem.SeriesItem(it) }
        topRated = rated.filter { it.rating != null }.sortedByDescending { it.rating }.take(20)
        hero = VODItem.heroPicks(movies, shows, limit = 6)
        favorites = app.library.favoriteTitles()
        favoriteIds = app.library.vodFavoriteIds()
        loaded = true
    }
    LaunchedEffect(revision, guideRevision, now.epochSecond / 60) {
        val favChannels = app.library.channels(Library.ChannelScope.Favorites, limit = 20)
        onNowFavorites = favChannels.isNotEmpty()
        val chosen = favChannels.ifEmpty { app.library.channels(Library.ChannelScope.Recent, limit = 20) }
        val at = Instant.now()
        val progs = chosen.mapNotNull { it.epgKey }.takeIf { it.isNotEmpty() }
            ?.let { app.library.programs(it, at, at.plusSeconds(60)) }.orEmpty()
        onNow = chosen.map { ch -> HomeOnNow(ch, ch.epgKey?.let { progs[it] }?.firstOrNull { it.isLive(at) }) }
    }
    LaunchedEffect(hero.map { it.id }, app.prefs.metadataEnabled) {
        enrichHero(app, hero, heroDetails, heroMeta)
    }

    val playlists = sources
    when {
        playlists == null -> Box(Modifier.fillMaxSize().background(palette.canvas))
        playlists.isEmpty() -> Welcome(Modifier.fillMaxSize().background(palette.canvas), onAddPlaylist)
        else -> {
            val heroItems = hero.map { heroDetails[it.id] ?: it }
            val pagerState = rememberPagerState(pageCount = { heroItems.size })
            val listState = rememberLazyListState()
            val atTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
            val currentHero = heroItems.getOrNull(pagerState.currentPage.coerceIn(0, (heroItems.size - 1).coerceAtLeast(0)))
            val currentMeta = currentHero?.let { heroMeta[it.id] }
            val ambient = rememberAmbientColor(
                listOf(currentMeta?.backdropURL, currentHero?.backdropURL, currentHero?.posterURL, currentMeta?.posterURL),
            )
            val screenHeight = LocalConfiguration.current.screenHeightDp.dp
            val heroHeight = (screenHeight * 0.64f).coerceIn(470.dp, 600.dp)

            LaunchedEffect(pagerState.currentPage, heroItems.size, pagerState.isScrollInProgress, isPlayerOpen, atTop) {
                if (heroItems.size > 1 && !pagerState.isScrollInProgress && !isPlayerOpen && atTop) {
                    delay(8000)
                    val next = (pagerState.currentPage + 1) % heroItems.size
                    pagerState.animateScrollToPage(next)
                }
            }

            val continueWatching = remember(cwAll) { cwAll.filterIsInstance<ContinueWatchingItem.Resume>() }
            val upNext = remember(cwAll) { cwAll.filterIsInstance<ContinueWatchingItem.NextEpisode>() }
            val isEmptyLibrary = loaded && heroItems.isEmpty() && movies.isEmpty() && shows.isEmpty() &&
                cwAll.isEmpty() && onNow.isEmpty() && favorites.isEmpty()

            fun openTitle(item: VODItem) = if (item.isMovie) onOpenMovie(item.mediaId) else onOpenSeries(item.mediaId)
            fun copyTitle(title: String) {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Title", title))
            }

            Box(Modifier.fillMaxSize().background(palette.canvas)) {
                if (heroItems.isNotEmpty()) {
                    ScrollingAmbientBackdrop(ambient, heroHeight, listState, itemSpacing = 26.dp)
                }
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = {
                        scope.launch {
                            refreshing = true
                            try { playlists.forEach { app.sync.sync(it.id) } } finally { refreshing = false }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = BOTTOM_BAR_CLEARANCE),
                        verticalArrangement = Arrangement.spacedBy(26.dp),
                    ) {
                        if (heroItems.isNotEmpty()) {
                            item(key = "hero") {
                                Box(Modifier.fillMaxWidth().height(heroHeight)) {
                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = Modifier.fillMaxWidth().height(heroHeight),
                                    ) { page ->
                                        val item = heroItems[page]
                                        val meta = heroMeta[item.id]
                                        val pageOffset = pagerState.getOffsetDistanceInPages(page)
                                        HomeHeroSlide(
                                            item = item,
                                            meta = meta,
                                            ambient = ambient,
                                            pageOffset = pageOffset,
                                            height = heroHeight,
                                            onPlay = { scope.launch { playVodItem(app, item, onPlay) } },
                                            onMoreInfo = { openTitle(item) },
                                        )
                                    }
                                    if (heroItems.size > 1) {
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 14.dp)
                                                .semantics { contentDescription = "${pagerState.currentPage + 1} of ${heroItems.size}" },
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            repeat(heroItems.size) { i ->
                                                val width by animateDpAsState(
                                                    targetValue = if (i == pagerState.currentPage) 20.dp else 6.dp,
                                                    animationSpec = cinemaSpring(dampingRatio = 0.78f, stiffness = 480f),
                                                    label = "heroDot",
                                                )
                                                Box(
                                                    Modifier
                                                        .size(width, 6.dp)
                                                        .background(
                                                            Color.White.copy(alpha = if (i == pagerState.currentPage) 0.96f else 0.34f),
                                                            RoundedCornerShape(3.dp),
                                                        ),
                                                )
                                            }
                                        }
                                    }
                                    CinemaCircleButton(
                                        icon = Icons.Filled.Settings,
                                        contentDescription = stringResource(R.string.settings),
                                        onClick = onOpenSettings,
                                        size = 40.dp,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .statusBarsPadding()
                                            .padding(top = 10.dp, end = 16.dp),
                                    )
                                }
                            }
                        } else {
                            item(key = "header") {
                                TabHeader(title = stringResource(R.string.nav_home), onOpenSettings = onOpenSettings)
                            }
                        }

                        if (continueWatching.isNotEmpty()) {
                            item(key = "continue") {
                                ShelfSection("Continue Watching") {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(continueWatching, key = { it.id }) { item ->
                                            val p = item.progress
                                            LandscapeCard(
                                                title = p.title,
                                                subtitle = p.subtitle,
                                                caption = if (p.duration > 0) formatTimeLeft(p.duration - p.position) else null,
                                                imageURLs = listOf(p.posterURL),
                                                progress = p.fraction.toFloat(),
                                                onClick = { scope.launch { playContinueItem(app, item, onPlay) } },
                                                onLongClick = { cwMenu = item },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (upNext.isNotEmpty()) {
                            item(key = "upNext") {
                                ShelfSection("Up Next") {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(upNext, key = { it.id }) { item ->
                                            val p = item.progress
                                            LandscapeCard(
                                                title = p.title,
                                                subtitle = "S${item.episode.season}, E${item.episode.number} · Next Episode",
                                                caption = item.episode.title.takeIf { it.isNotBlank() },
                                                imageURLs = listOf(item.episode.imageURL, p.posterURL),
                                                badge = "Up Next",
                                                onClick = { scope.launch { playContinueItem(app, item, onPlay) } },
                                                onLongClick = { cwMenu = item },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (onNow.isNotEmpty()) {
                            item(key = "onNow") {
                                ShelfSection(
                                    title = "On Now",
                                    subtitle = if (onNowFavorites) "Favorites" else "Recently watched",
                                    actionLabel = "Live TV",
                                    onAction = onOpenLive,
                                ) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(onNow, key = { it.channel.id }) { (ch, prog) ->
                                            OnNowCard(
                                                channel = ch,
                                                program = prog,
                                                now = now,
                                                onClick = { onPlay(PlaybackItem.Live(ch, onNow.map { it.channel })) },
                                                onLongClick = { channelMenu = ch },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (movies.isNotEmpty()) {
                            item(key = "recentMovies") {
                                HomePosterShelf(
                                    title = "Recently Added Movies",
                                    items = movies.map { VODItem.MovieItem(it) },
                                    onOpen = ::openTitle,
                                    onLongClick = { posterMenu = it },
                                )
                            }
                        }

                        if (shows.isNotEmpty()) {
                            item(key = "recentShows") {
                                HomePosterShelf(
                                    title = "Recently Added Shows",
                                    items = shows.map { VODItem.SeriesItem(it) },
                                    onOpen = ::openTitle,
                                    onLongClick = { posterMenu = it },
                                )
                            }
                        }

                        if (topRated.isNotEmpty()) {
                            item(key = "topRated") {
                                ShelfSection("Top Rated") {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(topRated, key = { it.id }) { item ->
                                            val rating = item.rating?.let { "★ ${VODFormat.rating(it)}" }
                                            FeatureCard(
                                                title = item.title,
                                                subtitle = listOfNotNull(item.year, VODFormat.genres(item.genre, 2)).joinToString(" · ").ifEmpty { null },
                                                ratingText = rating,
                                                imageURLs = listOf(item.backdropURL, item.posterURL),
                                                onClick = { openTitle(item) },
                                                onLongClick = { posterMenu = item },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (favorites.isNotEmpty()) {
                            item(key = "favorites") {
                                HomePosterShelf(
                                    title = "Your Favorites",
                                    items = favorites,
                                    onOpen = ::openTitle,
                                    onLongClick = { posterMenu = it },
                                )
                            }
                        }

                        if (isEmptyLibrary) {
                            item(key = "empty") {
                                val syncing = syncProgress != null && !syncProgress!!.done
                                val syncError = playlists.firstNotNullOfOrNull { it.lastError }
                                    ?: if (playlists.any { it.needsPassword }) "Enter your playlist password to sync." else null
                                when {
                                    syncing -> Column(
                                        Modifier.fillMaxWidth().padding(vertical = 64.dp, horizontal = 32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        CircularProgressIndicator(color = palette.accent)
                                        Text("Getting Your Library Ready", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                                        Text(syncProgress?.step ?: "Syncing your playlists in the background.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                                    }
                                    syncError != null -> EmptyState(
                                        title = "Couldn't load your playlist",
                                        detail = syncError,
                                        action = "Check playlists",
                                        scrollable = false,
                                        onAction = onOpenPlaylists,
                                    )
                                    playlists.none { it.lastSyncedAt != null } -> EmptyState(
                                        title = "Not synced yet",
                                        detail = "Pull down to refresh or check your playlist settings.",
                                        action = "Retry sync",
                                        scrollable = false,
                                        onAction = { scope.launch { playlists.forEach { app.sync.sync(it.id) } } },
                                    )
                                    else -> EmptyState(
                                        title = "Nothing Here Yet",
                                        detail = "Browse your live channels or add a playlist with movies and shows.",
                                        action = "Browse Live TV",
                                        scrollable = false,
                                        onAction = onOpenLive,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            cwMenu?.let { item ->
                val p = item.progress
                val playLabel = when (item) {
                    is ContinueWatchingItem.Resume -> "Resume"
                    is ContinueWatchingItem.NextEpisode -> "Play S${item.episode.season}, E${item.episode.number}"
                }
                ActionSheet(
                    title = p.title,
                    actions = listOf(
                        SheetAction(playLabel, Icons.Filled.PlayArrow) { scope.launch { playContinueItem(app, item, onPlay) } },
                        SheetAction(if (p.kind == MediaKind.MOVIE) "Go to movie" else "Go to show", Icons.Filled.Info) {
                            if (p.kind == MediaKind.MOVIE) onOpenMovie(p.mediaId) else p.seriesId?.let(onOpenSeries)
                        },
                        SheetAction("Mark as watched", Icons.Filled.CheckCircle) { scope.launch { app.library.markWatched(p, watched = true) } },
                        SheetAction("Remove from Continue Watching", Icons.Filled.Close) {
                            scope.launch {
                                when (item) {
                                    is ContinueWatchingItem.Resume -> app.library.deleteProgress(p.mediaId)
                                    is ContinueWatchingItem.NextEpisode -> app.library.markWatched(p, watched = false)
                                }
                            }
                        },
                    ),
                    onDismiss = { cwMenu = null },
                )
            }

            channelMenu?.let { ch ->
                ActionSheet(
                    title = ch.displayName,
                    actions = listOf(
                        SheetAction("Play", Icons.Filled.PlayArrow) { onPlay(PlaybackItem.Live(ch, onNow.map { it.channel })) },
                        SheetAction(
                            if (ch.isFavorite) "Remove from favorites" else "Add to favorites",
                            if (ch.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        ) { app.scope.launch { app.library.setFavorite(ch.id, !ch.isFavorite) } },
                        SheetAction("Hide channel", Icons.Filled.VisibilityOff) { app.scope.launch { app.library.setChannelHidden(ch.id, true) } },
                    ),
                    onDismiss = { channelMenu = null },
                )
            }

            posterMenu?.let { item ->
                val isFav = item.mediaId in favoriteIds
                TitleActionSheet(
                    title = item.title,
                    isSeries = !item.isMovie,
                    isFavorite = isFav,
                    onPlay = { scope.launch { playVodItem(app, item, onPlay) } },
                    onOpenDetail = { openTitle(item) },
                    onToggleFavorite = { app.scope.launch { app.library.setVodFavorite(item.mediaId, !item.isMovie, !isFav) } },
                    onCopyTitle = { copyTitle(item.title) },
                    onDismiss = { posterMenu = null },
                )
            }
        }
    }
}

@Composable
private fun HomeHeroSlide(
    item: VODItem,
    meta: MediaMetadata?,
    ambient: Color?,
    pageOffset: Float,
    height: Dp,
    onPlay: () -> Unit,
    onMoreInfo: () -> Unit,
) {
    val palette = AntennaPalette.colors
    var logoFailed by remember(meta?.logoURL) { mutableStateOf(false) }
    val rating = VODRating.of(item.rating, meta)?.text
    val details = listOfNotNull(
        item.year ?: meta?.year,
        VODFormat.genres(item.genre, 2) ?: meta?.genres?.take(2)?.joinToString(", ")?.ifEmpty { null },
        rating,
    ).joinToString(" · ")
    val synopsis = item.plot ?: meta?.overview

    Box(Modifier.fillMaxWidth().height(height).clipToBounds()) {
        ArtworkImage(
            urls = listOf(meta?.backdropURL, item.backdropURL, item.posterURL, meta?.posterURL),
            title = item.title,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = pageOffset * 44.dp.toPx() },
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            showTitleFallback = false,
        )
        HeroScrim(ambient)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 38.dp)
                .graphicsLayer { alpha = (1f - kotlin.math.abs(pageOffset) * 1.1f).coerceIn(0f, 1f) },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.kindLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
            )
            if (!meta?.logoURL.isNullOrBlank() && !logoFailed) {
                AsyncImage(
                    model = meta.logoURL,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    modifier = Modifier.height(68.dp).widthIn(max = 260.dp),
                    onError = { logoFailed = true },
                )
            } else {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!synopsis.isNullOrBlank()) {
                Text(
                    text = synopsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CinemaPrimaryButton(text = "Play", icon = Icons.Filled.PlayArrow, onClick = onPlay)
                CinemaSecondaryButton(text = "More Info", icon = Icons.Filled.Info, onClick = onMoreInfo)
            }
        }
    }
}

@Composable
private fun HomePosterShelf(
    title: String,
    items: List<VODItem>,
    onOpen: (VODItem) -> Unit,
    onLongClick: (VODItem) -> Unit,
) {
    ShelfSection(title) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                PosterCard(
                    title = item.title,
                    subtitle = item.year,
                    imageURLs = listOf(item.posterURL),
                    onClick = { onOpen(item) },
                    onLongClick = { onLongClick(item) },
                )
            }
        }
    }
}

private suspend fun enrichHero(
    app: MobileApplication,
    hero: List<VODItem>,
    details: MutableMap<String, VODItem>,
    meta: MutableMap<String, MediaMetadata?>,
) = coroutineScope {
    val fetchMeta = app.prefs.metadataEnabled
    hero.map { item ->
        async {
            if (item is VODItem.MovieItem && item.id !in details && (item.backdropURL == null || item.plot == null)) {
                val m = item.movie
                runCatching { app.sync.movieDetails(m) }.getOrNull()?.let { d ->
                    details[item.id] = VODItem.MovieItem(
                        m.copy(
                            backdropURL = d.backdropURL?.ifEmpty { null } ?: m.backdropURL,
                            posterURL = d.posterURL?.ifEmpty { null } ?: m.posterURL,
                            plot = d.plot?.ifEmpty { null } ?: m.plot,
                            genre = d.genre?.ifEmpty { null } ?: m.genre,
                            rating = d.rating?.takeIf { it > 0 } ?: m.rating,
                            releaseDate = d.releaseDate?.ifEmpty { null } ?: m.releaseDate,
                        ),
                    )
                }
            }
            if (fetchMeta && item.id !in meta) {
                meta[item.id] = runCatching {
                    when (item) {
                        is VODItem.MovieItem -> app.metadata.metadata(item.movie)
                        is VODItem.SeriesItem -> app.metadata.metadata(item.series)
                    }
                }.getOrNull()
            }
        }
    }.awaitAll()
}

internal suspend fun playVodItem(app: MobileApplication, item: VODItem, onPlay: (PlaybackItem) -> Unit) {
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
                is SmartContinueWatching.Entry.Resume ->
                    episodes.firstOrNull { it.id == next.progress.mediaId }?.let { onPlay(PlaybackItem.EpisodeItem(it, s, episodes, next.progress.position)) }
                is SmartContinueWatching.Entry.NextEpisode ->
                    episodes.firstOrNull { it.id == next.episode.id }?.let { onPlay(PlaybackItem.EpisodeItem(it, s, episodes)) }
                null -> {
                    val first = episodes.minWith(compareBy({ if (it.season == 0) Int.MAX_VALUE else it.season }, { it.number }))
                    onPlay(PlaybackItem.EpisodeItem(first, s, episodes))
                }
            }
        }
    }
}

private suspend fun playContinueItem(app: MobileApplication, item: ContinueWatchingItem, onPlay: (PlaybackItem) -> Unit) {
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
