package app.tuner.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tuner.core.metadata.CastMember
import app.tuner.core.metadata.EpisodeMetadata
import app.tuner.core.metadata.MediaMetadata
import app.tuner.core.metadata.VODRating
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.Episode
import app.tuner.core.models.EpisodeNavigation
import app.tuner.core.models.MediaKind
import app.tuner.core.models.Movie
import app.tuner.core.models.Series
import app.tuner.core.models.SmartContinueWatching
import app.tuner.core.models.VODDetails
import app.tuner.core.models.VODFormat
import app.tuner.core.models.WatchProgress
import app.tuner.data.Change
import app.tuner.mobile.R
import app.tuner.mobile.app
import app.tuner.player.PlaybackItem
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Full-bleed movie detail page (MOV-1…MOV-4): ambient-tinted hero backdrop, logo/title, rating & genres, primary
 * Play/Resume pill, circular Favorite & More buttons, Cast shelf, and structured About card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovieDetailScreen(id: String, onBack: () -> Unit, onPlay: (PlaybackItem) -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val palette = AntennaPalette.colors
    val scope = rememberCoroutineScope()

    var movie by remember { mutableStateOf<Movie?>(null) }
    var meta by remember { mutableStateOf<MediaMetadata?>(null) }
    var progress by remember { mutableStateOf<WatchProgress?>(null) }
    var isFavorite by remember { mutableStateOf(false) }
    var originText by remember { mutableStateOf<String?>(null) }
    var playlistName by remember { mutableStateOf<String?>(null) }
    var categoryName by remember { mutableStateOf<String?>(null) }
    var moreOpen by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { app.database.changes.collect { if (it != Change.GUIDE) revision++ } }
    LaunchedEffect(id, revision) {
        progress = app.library.progress(id)
        isFavorite = app.library.isVodFavorite(id)
    }
    LaunchedEffect(id) {
        val m = app.library.movie(id) ?: return@LaunchedEffect
        movie = m
        val source = app.library.source(m.sourceId)?.name
        val category = m.categoryId?.let { cid -> app.library.categories(CategoryKind.MOVIE).firstOrNull { it.id == cid }?.displayName }
        playlistName = source
        categoryName = category
        originText = listOfNotNull(source, category).joinToString(" › ").ifEmpty { null }
        val (d, md) = coroutineScope {
            val detailsDeferred = async { runCatching { app.sync.movieDetails(m) }.getOrNull() }
            val metaDeferred = async { if (app.prefs.metadataEnabled) runCatching { app.metadata.metadata(m) }.getOrNull() else null }
            detailsDeferred.await() to metaDeferred.await()
        }
        movie = mergeMovieDetails(m, d)
        meta = md
    }

    val m = movie ?: run { Box(Modifier.fillMaxSize().background(palette.canvas)); return }
    val ambient = rememberAmbientColor(listOf(meta?.backdropURL, m.backdropURL, m.posterURL, meta?.posterURL))
    val resumable = app.prefs.resumePlayback && progress != null && !progress!!.completed && progress!!.position > 10
    val plot = m.plot?.takeIf { it.isNotBlank() } ?: meta?.overview?.takeIf { it.isNotBlank() }
    val rating = VODRating.of(m.rating, meta)?.text
    val runtimeSec = m.durationSeconds?.takeIf { it > 0 } ?: meta?.runtimeMinutes?.times(60)
    val genres = parseGenres(m.genre, meta?.genres)
    val heroHeight = 460.dp

    val detailsLine = listOfNotNull(
        VODFormat.year(m.year, m.releaseDate) ?: meta?.year,
        runtimeSec?.let(::formatDuration),
        m.containerExtension?.uppercase()?.ifEmpty { null },
        if (progress?.completed == true) "Watched" else null,
    ).joinToString(" · ")

    val cast = remember(meta?.cast, m.cast) {
        meta?.cast?.takeIf { it.isNotEmpty() } ?: m.cast?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.take(12)?.map { CastMember(it) }.orEmpty()
    }

    val infoRows = buildList {
        meta?.originalTitle?.takeIf { it.isNotBlank() && !it.equals(m.name, true) }?.let { add("Original Title" to it) }
        (m.director?.takeIf { it.isNotBlank() } ?: meta?.directors?.takeIf { it.isNotEmpty() }?.joinToString(", "))?.let { add("Director" to it) }
        meta?.writers?.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { add("Writers" to it) }
        if (genres.isNotEmpty()) add("Genres" to genres.joinToString(", "))
        (m.releaseDate?.takeIf { it.isNotBlank() } ?: meta?.releaseDate?.takeIf { it.isNotBlank() })?.let { add("Released" to it) }
        runtimeSec?.let { add("Duration" to formatDuration(it)) }
        meta?.country?.takeIf { it.isNotBlank() }?.let { add("Country" to it) }
        m.containerExtension?.takeIf { it.isNotBlank() }?.uppercase()?.let { add("Format" to it) }
        playlistName?.let { add("Playlist" to it) }
        categoryName?.let { add("Category" to it) }
    }

    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(palette.canvas)) {
        ScrollingAmbientBackdrop(ambient, heroHeight, listState, itemSpacing = 24.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = BOTTOM_BAR_CLEARANCE),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item(key = "hero") {
                DetailHero(
                    kindLabel = "Movie",
                    title = m.name,
                    logoURL = meta?.logoURL,
                    backdropURLs = listOf(meta?.backdropURL, m.backdropURL, m.posterURL, meta?.posterURL),
                    ambient = ambient,
                    height = heroHeight,
                    metadataLine = detailsLine,
                    ratingText = rating,
                    genres = genres.take(4),
                    origin = originText,
                    onBack = onBack,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CinemaPrimaryButton(
                                text = if (resumable) "Resume" else "Play",
                                icon = Icons.Filled.PlayArrow,
                                onClick = { onPlay(PlaybackItem.MovieItem(m, if (resumable) progress!!.position else null)) },
                            )
                            if (resumable) {
                                CinemaCircleButton(
                                    icon = Icons.Filled.Replay,
                                    contentDescription = "Play from start",
                                    onClick = { onPlay(PlaybackItem.MovieItem(m, null)) },
                                    size = 46.dp,
                                )
                            }
                            CinemaCircleButton(
                                icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                onClick = {
                                    val next = !isFavorite
                                    isFavorite = next
                                    app.scope.launch { app.library.setVodFavorite(m.id, isSeries = false, favorite = next) }
                                },
                                size = 46.dp,
                                tint = if (isFavorite) palette.accent else Color.White,
                            )
                            CinemaCircleButton(
                                icon = Icons.Filled.MoreHoriz,
                                contentDescription = "More options",
                                onClick = { moreOpen = true },
                                size = 46.dp,
                            )
                        }
                        if (resumable && progress != null && progress!!.duration > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ArtworkProgressBar(progress!!.fraction.toFloat(), Modifier.width(150.dp))
                                Text(formatTimeLeft(progress!!.duration - progress!!.position), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                            }
                        }
                    }
                }
            }

            if (cast.isNotEmpty()) {
                item(key = "cast") { CastShelf(cast) }
            }

            if (!plot.isNullOrBlank() || infoRows.isNotEmpty()) {
                item(key = "about") {
                    AboutCard(plot = plot, rows = infoRows, metadataSource = meta?.source)
                }
            }
        }
    }

    if (moreOpen) {
        val watched = progress?.completed == true
        val record = progress ?: WatchProgress(
            mediaId = m.id,
            kind = MediaKind.MOVIE,
            sourceId = m.sourceId,
            title = m.name,
            subtitle = m.year,
            posterURL = m.backdropURL ?: m.posterURL,
            position = 0.0,
            duration = (runtimeSec ?: 0).toDouble(),
        )
        ActionSheet(
            title = m.name,
            actions = buildList {
                add(SheetAction(if (watched) "Mark as unwatched" else "Mark as watched", Icons.Filled.CheckCircle) {
                    scope.launch { app.library.markWatched(record, watched = !watched) }
                })
                if (progress != null) {
                    add(SheetAction("Remove from Continue Watching", Icons.Filled.Close) {
                        scope.launch { app.library.deleteProgress(m.id) }
                    })
                }
                add(SheetAction("Copy title", Icons.Filled.ContentCopy) {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Title", m.name))
                })
            },
            onDismiss = { moreOpen = false },
        )
    }
}

/**
 * Full-bleed TV show detail page (SER-1…SER-6): ambient hero, smart Play/Resume CTA, season picker pills,
 * episode cards with stills/progress/watched badges, TV Time–style earlier-episodes prompt, cast, and about card.
 */
@Composable
fun SeriesDetailScreen(id: String, onBack: () -> Unit, onPlay: (PlaybackItem) -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val palette = AntennaPalette.colors
    val scope = rememberCoroutineScope()

    var series by remember { mutableStateOf<Series?>(null) }
    var meta by remember { mutableStateOf<MediaMetadata?>(null) }
    var episodes by remember { mutableStateOf<List<Episode>>(emptyList()) }
    var progress by remember { mutableStateOf<Map<String, WatchProgress>>(emptyMap()) }
    var isFavorite by remember { mutableStateOf(false) }
    var selectedSeason by remember { mutableStateOf<Int?>(null) }
    var originText by remember { mutableStateOf<String?>(null) }
    var playlistName by remember { mutableStateOf<String?>(null) }
    var categoryName by remember { mutableStateOf<String?>(null) }
    var episodeMenu by remember { mutableStateOf<Episode?>(null) }
    var markEarlierPrompt by remember { mutableStateOf<Pair<Episode, List<Episode>>?>(null) }
    var moreOpen by remember { mutableStateOf(false) }
    var confirmMarkShowWatched by remember { mutableStateOf<Boolean?>(null) }
    var revision by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { app.database.changes.collect { if (it != Change.GUIDE) revision++ } }
    LaunchedEffect(id, revision) {
        progress = app.library.progress(id, forSeries = true)
        isFavorite = app.library.isVodFavorite(id)
    }
    LaunchedEffect(id) {
        val s = app.library.seriesItem(id) ?: return@LaunchedEffect
        val stored = app.library.episodes(id)
        series = s
        episodes = stored
        val source = app.library.source(s.sourceId)?.name
        val category = s.categoryId?.let { cid -> app.library.categories(CategoryKind.SERIES).firstOrNull { it.id == cid }?.displayName }
        playlistName = source
        categoryName = category
        originText = listOfNotNull(source, category).joinToString(" › ").ifEmpty { null }
        val (fetched, md) = coroutineScope {
            val epDeferred = async { runCatching { app.sync.episodes(s) }.getOrDefault(stored) }
            val metaDeferred = async { if (app.prefs.metadataEnabled) runCatching { app.metadata.metadata(s) }.getOrNull() else null }
            epDeferred.await() to metaDeferred.await()
        }
        if (fetched != stored) episodes = fetched
        meta = md
    }

    val s = series ?: run { Box(Modifier.fillMaxSize().background(palette.canvas)); return }
    val ambient = rememberAmbientColor(listOf(meta?.backdropURL, s.backdropURL, s.coverURL, meta?.posterURL))
    val seasons = remember(episodes) { episodes.map { it.season }.distinct().sortedWith(compareBy { if (it == 0) Int.MAX_VALUE else it }) }
    val nextEntry = remember(episodes, progress) {
        SmartContinueWatching.rank(progress.values.toList(), mapOf(s.id to episodes), Instant.now(), 1).firstOrNull()
    }
    val resumePair = (nextEntry as? SmartContinueWatching.Entry.Resume)?.progress?.let { p ->
        episodes.firstOrNull { it.id == p.mediaId }?.let { it to p.position }
    }
    val upNextEp = (nextEntry as? SmartContinueWatching.Entry.NextEpisode)?.episode?.let { e ->
        episodes.firstOrNull { it.id == e.id }
    }
    val shownSeason = selectedSeason ?: resumePair?.first?.season ?: upNextEp?.season ?: seasons.firstOrNull()
    val seasonEpisodes = remember(episodes, shownSeason) {
        episodes.filter { it.season == shownSeason }.sortedBy { it.number }
    }
    val genres = parseGenres(s.genre, meta?.genres)
    val rating = VODRating.of(s.rating, meta)?.text
    val regularSeasonCount = seasons.count { it > 0 }
    val metadataLine = listOfNotNull(
        VODFormat.year(s.year, s.releaseDate) ?: meta?.year,
        if (regularSeasonCount > 0) if (regularSeasonCount == 1) "1 season" else "$regularSeasonCount seasons" else null,
    ).joinToString(" · ")
    val plot = s.plot?.takeIf { it.isNotBlank() } ?: meta?.overview?.takeIf { it.isNotBlank() }
    val heroHeight = 450.dp

    val cast = remember(meta?.cast, s.cast) {
        meta?.cast?.takeIf { it.isNotEmpty() } ?: s.cast?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.take(12)?.map { CastMember(it) }.orEmpty()
    }

    fun episodeRecord(ep: Episode): WatchProgress = progress[ep.id] ?: WatchProgress(
        mediaId = ep.id,
        kind = MediaKind.EPISODE,
        sourceId = ep.sourceId,
        seriesId = s.id,
        title = s.name,
        subtitle = "S${ep.season}, E${ep.number} · ${ep.title}",
        posterURL = ep.imageURL ?: s.backdropURL ?: s.coverURL,
        position = 0.0,
        duration = (ep.durationSeconds ?: 0).toDouble(),
    )

    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(palette.canvas)) {
        ScrollingAmbientBackdrop(ambient, heroHeight, listState, itemSpacing = 16.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = BOTTOM_BAR_CLEARANCE),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "hero") {
                DetailHero(
                    kindLabel = "TV Show",
                    title = s.name,
                    logoURL = meta?.logoURL,
                    backdropURLs = listOf(meta?.backdropURL, s.backdropURL, s.coverURL, meta?.posterURL),
                    ambient = ambient,
                    height = heroHeight,
                    metadataLine = metadataLine,
                    ratingText = rating,
                    genres = genres.take(4),
                    origin = originText,
                    onBack = onBack,
                ) {
                    val primaryEp = resumePair?.first ?: upNextEp ?: episodes.firstOrNull { it.season == seasons.firstOrNull() }
                    val primaryLabel = when {
                        resumePair != null -> "Resume S${resumePair.first.season}, E${resumePair.first.number}"
                        upNextEp != null -> "Play S${upNextEp.season}, E${upNextEp.number}"
                        primaryEp != null -> "Play S${primaryEp.season}, E${primaryEp.number}"
                        else -> "Episodes loading…"
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CinemaPrimaryButton(
                            text = primaryLabel,
                            icon = if (primaryEp != null) Icons.Filled.PlayArrow else null,
                            enabled = primaryEp != null,
                            onClick = {
                                primaryEp?.let { ep ->
                                    onPlay(PlaybackItem.EpisodeItem(ep, s, episodes, if (resumePair?.first?.id == ep.id) resumePair.second else null))
                                }
                            },
                        )
                        if (resumePair != null) {
                            CinemaCircleButton(
                                icon = Icons.Filled.Replay,
                                contentDescription = "Play from start",
                                onClick = { onPlay(PlaybackItem.EpisodeItem(resumePair.first, s, episodes, null)) },
                                size = 46.dp,
                            )
                        }
                        CinemaCircleButton(
                            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                            onClick = {
                                val next = !isFavorite
                                isFavorite = next
                                app.scope.launch { app.library.setVodFavorite(s.id, isSeries = true, favorite = next) }
                            },
                            size = 46.dp,
                            tint = if (isFavorite) palette.accent else Color.White,
                        )
                        CinemaCircleButton(
                            icon = Icons.Filled.MoreHoriz,
                            contentDescription = "More options",
                            onClick = { moreOpen = true },
                            size = 46.dp,
                        )
                    }
                }
            }

            if (seasons.isNotEmpty()) {
                item(key = "seasons") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(seasons, key = { it }) { season ->
                                CinemaChip(
                                    label = if (season == 0) "Specials" else "Season $season",
                                    selected = season == shownSeason,
                                    onClick = { selectedSeason = season },
                                )
                            }
                        }
                        Text(
                            text = if (seasonEpisodes.size == 1) "1 episode" else "${seasonEpisodes.size} episodes",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            } else {
                item(key = "noEpisodes") {
                    Text(
                        text = "Loading episodes…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }

            items(seasonEpisodes, key = { it.id }) { ep ->
                val epMeta = meta?.episode(ep.season, ep.number)
                val p = progress[ep.id]
                EpisodeRowCard(
                    episode = ep,
                    series = s,
                    meta = epMeta,
                    progress = p,
                    isUpNext = ep.id == upNextEp?.id,
                    onClick = {
                        val resumeAt = p?.takeIf { !it.completed && it.position > 10 }?.position
                        onPlay(PlaybackItem.EpisodeItem(ep, s, episodes, resumeAt))
                    },
                    onLongClick = { episodeMenu = ep },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            if (cast.isNotEmpty()) {
                item(key = "cast") { Spacer(Modifier.height(8.dp)); CastShelf(cast) }
            }

            val infoRows = buildList {
                (s.director?.takeIf { it.isNotBlank() } ?: meta?.directors?.takeIf { it.isNotEmpty() }?.joinToString(", "))?.let { add("Director" to it) }
                if (genres.isNotEmpty()) add("Genres" to genres.joinToString(", "))
                (s.releaseDate?.takeIf { it.isNotBlank() } ?: meta?.releaseDate?.takeIf { it.isNotBlank() })?.let { add("First Aired" to it) }
                meta?.country?.takeIf { it.isNotBlank() }?.let { add("Country" to it) }
                playlistName?.let { add("Playlist" to it) }
                categoryName?.let { add("Category" to it) }
            }
            if (!plot.isNullOrBlank() || infoRows.isNotEmpty()) {
                item(key = "about") {
                    AboutCard(plot = plot, rows = infoRows, metadataSource = meta?.source)
                }
            }
        }
    }

    episodeMenu?.let { ep ->
        val p = progress[ep.id]
        val watched = p?.completed == true
        val inProgress = p != null && !p.completed && p.position > 10
        ActionSheet(
            title = "S${ep.season}, E${ep.number} · ${ep.title}",
            actions = buildList {
                add(SheetAction(if (inProgress) "Resume" else "Play", Icons.Filled.PlayArrow) {
                    onPlay(PlaybackItem.EpisodeItem(ep, s, episodes, if (inProgress) p.position else null))
                })
                if (inProgress) {
                    add(SheetAction("Play from beginning", Icons.Filled.Replay) {
                        onPlay(PlaybackItem.EpisodeItem(ep, s, episodes, null))
                    })
                }
                add(SheetAction(if (watched) "Mark as unwatched" else "Mark as watched", Icons.Filled.CheckCircle) {
                    if (!watched) {
                        val watchedIds = progress.filterValues { it.completed }.keys
                        val earlier = EpisodeNavigation.unwatchedBefore(ep.id, episodes, watchedIds)
                        if (earlier.isNotEmpty()) {
                            markEarlierPrompt = ep to earlier
                        } else {
                            scope.launch { app.library.markWatched(episodeRecord(ep), watched = true) }
                        }
                    } else {
                        scope.launch { app.library.markWatched(episodeRecord(ep), watched = false) }
                    }
                })
            },
            onDismiss = { episodeMenu = null },
        )
    }

    markEarlierPrompt?.let { (ep, earlier) ->
        AlertDialog(
            onDismissRequest = { markEarlierPrompt = null },
            containerColor = palette.surface2,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            title = { Text("Mark earlier episodes too?") },
            text = { Text("${earlier.size} earlier ${if (earlier.size == 1) "episode isn't" else "episodes aren't"} marked as watched yet.") },
            confirmButton = {
                TextButton(onClick = {
                    markEarlierPrompt = null
                    scope.launch {
                        earlier.forEach { app.library.markWatched(episodeRecord(it), watched = true) }
                        app.library.markWatched(episodeRecord(ep), watched = true)
                    }
                }) { Text("Mark all ${earlier.size + 1}", color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = {
                    markEarlierPrompt = null
                    scope.launch { app.library.markWatched(episodeRecord(ep), watched = true) }
                }) { Text("Only this episode", color = palette.inkSecondary) }
            },
        )
    }

    if (moreOpen) {
        val seasonAllWatched = seasonEpisodes.isNotEmpty() && seasonEpisodes.all { progress[it.id]?.completed == true }
        val showAllWatched = episodes.isNotEmpty() && episodes.all { progress[it.id]?.completed == true }
        ActionSheet(
            title = s.name,
            actions = buildList {
                if (seasonEpisodes.isNotEmpty()) {
                    add(SheetAction(
                        if (seasonAllWatched) "Mark season as unwatched" else "Mark season as watched",
                        Icons.Filled.CheckCircle,
                    ) {
                        scope.launch { seasonEpisodes.forEach { app.library.markWatched(episodeRecord(it), watched = !seasonAllWatched) } }
                    })
                }
                if (episodes.isNotEmpty()) {
                    add(SheetAction(
                        if (showAllWatched) "Mark show as unwatched" else "Mark show as watched",
                        Icons.Filled.CheckCircle,
                    ) { confirmMarkShowWatched = !showAllWatched })
                }
                add(SheetAction("Copy title", Icons.Filled.ContentCopy) {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Title", s.name))
                })
            },
            onDismiss = { moreOpen = false },
        )
    }

    confirmMarkShowWatched?.let { markWatched ->
        AlertDialog(
            onDismissRequest = { confirmMarkShowWatched = null },
            containerColor = palette.surface2,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            title = { Text(if (markWatched) "Mark show as watched?" else "Mark show as unwatched?") },
            text = { Text("This updates all ${episodes.size} episodes of ${s.name}.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmMarkShowWatched = null
                    scope.launch { episodes.forEach { app.library.markWatched(episodeRecord(it), watched = markWatched) } }
                }) { Text(if (markWatched) "Mark watched" else "Mark unwatched", color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmMarkShowWatched = null }) { Text("Cancel", color = palette.inkSecondary) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHero(
    kindLabel: String,
    title: String,
    logoURL: String?,
    backdropURLs: List<String?>,
    ambient: Color?,
    height: androidx.compose.ui.unit.Dp,
    metadataLine: String,
    ratingText: String?,
    genres: List<String>,
    origin: String?,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
) {
    val palette = AntennaPalette.colors
    var logoFailed by remember(logoURL) { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth().height(height)) {
        ArtworkImage(
            urls = backdropURLs,
            title = title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            showTitleFallback = false,
        )
        HeroScrim(ambient)
        CinemaCircleButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            onClick = onBack,
            size = 40.dp,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 10.dp, start = 16.dp),
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(kindLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.accent)
            if (!logoURL.isNullOrBlank() && !logoFailed) {
                AsyncImage(
                    model = logoURL,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    modifier = Modifier.height(66.dp).widthIn(max = 260.dp),
                    onError = { logoFailed = true },
                )
            } else {
                Text(title, style = MaterialTheme.typography.displaySmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!ratingText.isNullOrBlank()) {
                    CinemaBadge(ratingText, Color(0xCC1E1B12), Color(0xFFF5B942))
                }
                if (metadataLine.isNotEmpty()) {
                    Text(metadataLine, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (genres.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    genres.forEach { g ->
                        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f)) {
                            Text(g, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.1.sp),
                                color = Color.White.copy(alpha = 0.90f), modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp))
                        }
                    }
                }
            }
            if (!origin.isNullOrBlank()) {
                Text(origin, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(2.dp))
            actions()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRowCard(
    episode: Episode,
    series: Series,
    meta: EpisodeMetadata?,
    progress: WatchProgress?,
    isUpNext: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = AntennaPalette.colors
    val watched = progress?.completed == true
    val watching = progress?.takeIf { !it.completed && it.position > 10 }
    val displayTitle = remember(episode.title, meta?.title, episode.number) {
        val raw = episode.title.trim()
        val generic = raw.isEmpty() || raw.matches(Regex("^(episode\\s*\\d+|s\\d+e\\d+|\\d+x\\d+)$", RegexOption.IGNORE_CASE))
        if (generic && !meta?.title.isNullOrBlank()) meta.title!! else raw.ifEmpty { "Episode ${episode.number}" }
    }
    val subLine = listOfNotNull(
        when {
            watched -> "Watched"
            watching != null && watching.duration > 0 -> formatTimeLeft(watching.duration - watching.position)
            episode.durationSeconds?.takeIf { it > 0 } != null -> formatDuration(episode.durationSeconds!!)
            else -> null
        },
        (episode.airDate?.take(10)?.ifEmpty { null } ?: meta?.airDate?.take(10)?.ifEmpty { null }),
    ).joinToString(" · ")
    val overview = episode.plot?.takeIf { it.isNotBlank() } ?: meta?.overview?.takeIf { it.isNotBlank() }

    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface1,
        border = BorderStroke(if (isUpNext) 1.dp else 0.75.dp, if (isUpNext) palette.accent.copy(alpha = 0.7f) else palette.hairline),
        modifier = modifier
            .fillMaxWidth()
            .cinemaPressScale(interaction, pressedScale = 0.98f)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(132.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    ArtworkImage(
                        urls = listOf(episode.imageURL, meta?.stillURL, meta?.fallbackStillURL, series.backdropURL, series.coverURL),
                        title = "E${episode.number}",
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (watched) {
                        Surface(
                            shape = CircleShape,
                            color = palette.accent,
                            contentColor = palette.onAccent,
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, "Watched", Modifier.size(13.dp)) }
                        }
                    } else if (isUpNext) {
                        CinemaBadge("Up Next", palette.accent, palette.onAccent, Modifier.align(Alignment.TopStart).padding(6.dp))
                    }
                    if (watching != null && watching.fraction > 0) {
                        ArtworkProgressBar(watching.fraction.toFloat(), Modifier.align(Alignment.BottomCenter).padding(6.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "E${episode.number} · $displayTitle",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subLine.isNotEmpty()) {
                        Text(subLine, style = MaterialTheme.typography.bodySmall, color = if (isUpNext) palette.accent else palette.inkSecondary, maxLines = 1)
                    }
                }
            }
            if (!overview.isNullOrBlank()) {
                Text(overview, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CastShelf(cast: List<CastMember>) {
    val palette = AntennaPalette.colors
    ShelfSection("Cast") {
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(cast, key = { "${it.name}:${it.character}" }) { person ->
                val initials = person.name.split(' ').mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
                Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(fallbackBrush(person.name))
                            .border(0.75.dp, palette.hairline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(initials, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White.copy(alpha = 0.85f))
                        if (!person.photoURL.isNullOrBlank()) {
                            AsyncImage(
                                model = person.photoURL,
                                contentDescription = person.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Text(person.name, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp), color = palette.inkPrimary, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                    if (!person.character.isNullOrBlank()) {
                        Text(person.character!!, style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = palette.inkTertiary, maxLines = 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutCard(plot: String?, rows: List<Pair<String, String>>, metadataSource: String?) {
    val palette = AntennaPalette.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface1,
        border = BorderStroke(0.75.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("About", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            if (!plot.isNullOrBlank()) {
                Text(plot, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            }
            if (rows.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                rows.forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary, modifier = Modifier.width(96.dp))
                        Text(value, style = MaterialTheme.typography.bodySmall, color = palette.inkPrimary, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (!metadataSource.isNullOrBlank()) {
                Text("Metadata from $metadataSource", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = palette.inkTertiary)
            }
        }
    }
}

private fun parseGenres(providerGenre: String?, metadataGenres: List<String>?): List<String> {
    val fromProvider = providerGenre?.split(',', '/', '|')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    return if (fromProvider.isNotEmpty()) fromProvider else metadataGenres.orEmpty()
}

private fun mergeMovieDetails(m: Movie, d: VODDetails?): Movie = if (d == null) m else m.copy(
    backdropURL = d.backdropURL?.ifEmpty { null } ?: m.backdropURL,
    posterURL = d.posterURL?.ifEmpty { null } ?: m.posterURL,
    plot = d.plot?.ifEmpty { null } ?: m.plot,
    cast = d.cast?.ifEmpty { null } ?: m.cast,
    director = d.director?.ifEmpty { null } ?: m.director,
    genre = d.genre?.ifEmpty { null } ?: m.genre,
    releaseDate = d.releaseDate?.ifEmpty { null } ?: m.releaseDate,
    rating = d.rating?.takeIf { it > 0 } ?: m.rating,
    containerExtension = d.containerExtension?.ifEmpty { null } ?: m.containerExtension,
    durationSeconds = d.durationSeconds?.takeIf { it > 0 } ?: m.durationSeconds,
)
