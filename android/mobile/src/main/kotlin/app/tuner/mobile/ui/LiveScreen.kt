package app.tuner.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CalendarViewDay
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tuner.core.models.Category
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.Channel
import app.tuner.core.models.Program
import app.tuner.core.models.Source
import app.tuner.data.Change
import app.tuner.data.Library
import app.tuner.mobile.R
import app.tuner.mobile.app
import app.tuner.player.PlaybackItem
import app.tuner.shared.rememberScreenState
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private const val ALL = "all"
private const val FAVORITES = "favorites"
private const val RECENT = "recent"

private enum class LiveSort(val label: String) {
    PROVIDER("Provider order"), NAME("Name"), NUMBER("Channel number")
}

private fun scopeFor(key: String): Library.ChannelScope = when (key) {
    ALL -> Library.ChannelScope.All
    FAVORITES -> Library.ChannelScope.Favorites
    RECENT -> Library.ChannelScope.Recent
    else -> Library.ChannelScope.InCategory(key)
}

/**
 * Redesigned Live TV (LIV-1…LIV-6): inline header with Sort & Categories browser, optional source picker,
 * sleek search pill, category chips, an ambient "On Now" card strip at the top of All, and elevated dark channel
 * cards with progress bars, catch-up hints, and one-tap guide sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScreen(onOpenSettings: () -> Unit, onAddPlaylist: (Source.Kind) -> Unit, onPlay: (PlaybackItem) -> Unit) {
    val app = LocalContext.current.app
    val palette = AntennaPalette.colors
    val scope = rememberCoroutineScope()
    val memory = app.screens
    val sources by rememberSources()
    val syncProgress by app.sync.progress.collectAsState()
    var selected by rememberSaveable { mutableStateOf(ALL) }
    var selectedSourceId by rememberSaveable { mutableStateOf<String?>(null) }
    var liveSort by rememberSaveable { mutableStateOf(LiveSort.PROVIDER) }
    var filter by rememberSaveable { mutableStateOf("") }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var sourceMenuOpen by remember { mutableStateOf(false) }
    var categoryBrowserOpen by remember { mutableStateOf(false) }

    var categories by rememberScreenState("live.categories") { emptyList<Category>() }
    var channels by remember { mutableStateOf<List<Channel>?>(memory["live.channels.$selected"]) }
    var programmes by remember { mutableStateOf(memory["live.programmes"] ?: emptyMap<String, List<Program>>()) }
    var libraryRevision by remember { mutableIntStateOf(0) }
    var guideRevision by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var menuChannel by remember { mutableStateOf<Channel?>(null) }
    var menuCategory by remember { mutableStateOf<Category?>(null) }
    var renamingChannel by remember { mutableStateOf<Channel?>(null) }
    var renamingCategory by remember { mutableStateOf<Category?>(null) }
    var guideFor by remember { mutableStateOf<Channel?>(null) }
    val list = rememberLazyListState()
    val now by produceState(Instant.now()) { while (true) { delay(30_000); value = Instant.now() } }

    LaunchedEffect(Unit) { app.database.changes.collect { if (it == Change.GUIDE) guideRevision++ else libraryRevision++ } }
    LaunchedEffect(libraryRevision) {
        categories = app.library.categories(CategoryKind.LIVE)
        if (selected !in setOf(ALL, FAVORITES, RECENT) && categories.none { it.id == selected }) selected = ALL
    }

    var shown by remember { mutableStateOf<Triple<String, String, String?>?>(null) }
    LaunchedEffect(selected, filter, selectedSourceId, liveSort, libraryRevision, guideRevision) {
        val query = filter.trim()
        val wanted = Triple(selected, query, selectedSourceId)
        if (query.isNotEmpty() && shown != wanted) delay(250)
        val loadedRaw = app.library.channels(scopeFor(selected), search = query.ifEmpty { null })
        val bySource = if (selectedSourceId != null) loadedRaw.filter { it.sourceId == selectedSourceId } else loadedRaw
        val sorted = when (liveSort) {
            LiveSort.PROVIDER -> bySource
            LiveSort.NAME -> bySource.sortedBy { it.displayName.lowercase() }
            LiveSort.NUMBER -> bySource.sortedWith(compareBy<Channel> { it.number ?: Int.MAX_VALUE }.thenBy { it.displayName.lowercase() })
        }
        if (shown != null && shown != wanted) list.requestScrollToItem(0)
        shown = wanted
        channels = sorted
        if (query.isEmpty() && selectedSourceId == null && liveSort == LiveSort.PROVIDER) memory["live.channels.$selected"] = sorted
    }

    val step by remember { derivedStateOf { list.firstVisibleItemIndex / 20 } }
    LaunchedEffect(channels, step, guideRevision, now.epochSecond / 300) {
        val all = channels ?: return@LaunchedEffect
        val from = ((step - 1) * 20).coerceIn(0, all.size)
        val keys = all.subList(from, (from + 80).coerceAtMost(all.size)).mapNotNull { it.epgKey }.distinct()
        if (keys.isEmpty()) return@LaunchedEffect
        val at = Instant.now()
        val updated = programmes - keys.toSet() + app.library.programs(keys, at.minusSeconds(1800), at.plusSeconds(6 * 3600))
        if (updated != programmes) { programmes = updated; memory["live.programmes"] = updated }
    }

    val playlists = sources
    if (playlists == null) { Box(Modifier.fillMaxSize().background(palette.canvas)); return }
    if (playlists.isEmpty()) { Welcome(Modifier.fillMaxSize().background(palette.canvas), onAddPlaylist); return }

    val visibleCategories = remember(categories, selectedSourceId) {
        if (selectedSourceId != null) categories.filter { it.sourceId == selectedSourceId } else categories
    }
    val onNowHighlight = remember(channels, programmes, now, selected, filter) {
        if (selected != ALL || filter.isNotBlank()) emptyList()
        else {
            val all = channels.orEmpty()
            val favs = all.filter { it.isFavorite }
            val candidates = (favs.ifEmpty { all }).take(12)
            candidates.mapNotNull { ch ->
                val liveProg = ch.epgKey?.let { programmes[it] }?.firstOrNull { it.isLive(now) }
                if (liveProg != null || favs.isNotEmpty()) ch to liveProg else null
            }.take(8)
        }
    }

    fun play(channel: Channel) = onPlay(PlaybackItem.Live(channel, channels.orEmpty()))

    Column(Modifier.fillMaxSize().background(palette.canvas)) {
        TabHeader(
            title = stringResource(R.string.nav_live),
            count = channels?.size,
            onOpenSettings = onOpenSettings,
            extraActions = {
                Box {
                    CinemaCircleButton(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "Sort channels",
                        onClick = { sortMenuOpen = true },
                        size = 38.dp,
                        tint = palette.inkPrimary,
                        container = palette.surface2,
                        borderColor = palette.hairline,
                    )
                    DropdownMenu(sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        LiveSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                trailingIcon = { if (liveSort == option) Icon(Icons.Filled.Check, null) },
                                onClick = { liveSort = option; sortMenuOpen = false },
                            )
                        }
                    }
                }
                if (categories.isNotEmpty()) {
                    CinemaCircleButton(
                        icon = Icons.Filled.Category,
                        contentDescription = "Browse categories",
                        onClick = { categoryBrowserOpen = true },
                        size = 38.dp,
                        tint = palette.inkPrimary,
                        container = palette.surface2,
                        borderColor = palette.hairline,
                    )
                }
            },
        )

        CinemaSearchBar(
            value = filter,
            onValueChange = { filter = it },
            placeholder = "Filter channels",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playlists.size > 1) {
                item(key = "__source") {
                    Box {
                        val activeName = playlists.firstOrNull { it.id == selectedSourceId }?.name ?: "All Sources"
                        CinemaChip(
                            label = activeName,
                            selected = selectedSourceId != null,
                            trailingIcon = Icons.Filled.ExpandMore,
                            onClick = { sourceMenuOpen = true },
                        )
                        DropdownMenu(sourceMenuOpen, onDismissRequest = { sourceMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("All Sources") },
                                trailingIcon = { if (selectedSourceId == null) Icon(Icons.Filled.Check, null) },
                                onClick = { selectedSourceId = null; sourceMenuOpen = false },
                            )
                            playlists.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.name) },
                                    trailingIcon = { if (selectedSourceId == s.id) Icon(Icons.Filled.Check, null) },
                                    onClick = { selectedSourceId = s.id; sourceMenuOpen = false },
                                )
                            }
                        }
                    }
                }
            }
            items(listOf(ALL to "All", FAVORITES to "Favorites", RECENT to "Recent"), key = { it.first }) { (key, title) ->
                CinemaChip(title, selected == key, onClick = { selected = key })
            }
            items(visibleCategories, key = { it.id }) { category ->
                CinemaChip(
                    label = category.displayName,
                    selected = selected == category.id,
                    onClick = { selected = category.id },
                    onLongClick = { menuCategory = category },
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    try { playlists.forEach { app.sync.sync(it.id) } } finally { refreshing = false }
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            val rows = channels
            when {
                rows == null -> Column(
                    Modifier.fillMaxSize(),
                    Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = palette.accent)
                    Text("Loading channels…", color = palette.inkSecondary)
                }
                rows.isEmpty() -> NoChannels(
                    selected = selected,
                    filtering = filter.isNotBlank(),
                    playlists = playlists,
                    syncing = syncProgress != null && !syncProgress!!.done,
                    syncStep = syncProgress?.step,
                    onShowAll = { selected = ALL; filter = ""; selectedSourceId = null },
                    onRetry = { scope.launch { playlists.forEach { app.sync.sync(it.id) } } },
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = list,
                    contentPadding = PaddingValues(top = 4.dp, bottom = BOTTOM_BAR_CLEARANCE),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onNowHighlight.isNotEmpty()) {
                        item(key = "onNowStrip") {
                            Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "On Now",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(onNowHighlight, key = { it.first.id }) { (ch, prog) ->
                                        OnNowCard(
                                            channel = ch,
                                            program = prog,
                                            now = now,
                                            width = 228.dp,
                                            onClick = { play(ch) },
                                            onLongClick = { menuChannel = ch },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    items(rows, key = { it.id }) { channel ->
                        val guide = channel.epgKey?.let { programmes[it] }.orEmpty()
                        val current = guide.firstOrNull { it.isLive(now) }
                        val next = guide.firstOrNull { !it.start.isBefore(current?.end ?: now) && it != current }
                        ChannelCard(
                            channel = channel,
                            showNumber = app.prefs.showChannelNumbers,
                            current = current,
                            next = next,
                            now = now,
                            onClick = { play(channel) },
                            onLongClick = { menuChannel = channel },
                            onOpenGuide = channel.epgKey?.let { { guideFor = channel } },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }

    if (categoryBrowserOpen) {
        LiveCategoryBrowserSheet(
            categories = visibleCategories,
            selectedId = selected,
            onSelect = { selected = it; categoryBrowserOpen = false },
            onDismiss = { categoryBrowserOpen = false },
        )
    }

    menuChannel?.let { channel ->
        ActionSheet(channel.displayName, listOfNotNull(
            SheetAction("Play", Icons.Filled.PlayArrow) { play(channel) },
            if (channel.isFavorite) SheetAction("Remove from favorites", Icons.Filled.Star) { app.scope.launch { app.library.setFavorite(channel.id, false) } }
            else SheetAction("Add to favorites", Icons.Outlined.StarOutline) { app.scope.launch { app.library.setFavorite(channel.id, true) } },
            channel.epgKey?.let { SheetAction("Programmes", Icons.Filled.CalendarViewDay) { guideFor = channel } },
            SheetAction("Rename…", Icons.Filled.Edit) { renamingChannel = channel },
            SheetAction("Hide channel", Icons.Filled.VisibilityOff) { app.scope.launch { app.library.setChannelHidden(channel.id, true) } },
        )) { menuChannel = null }
    }
    menuCategory?.let { category ->
        ActionSheet(category.displayName, listOf(
            SheetAction("Rename…", Icons.Filled.Edit) { renamingCategory = category },
            SheetAction("Hide category", Icons.Filled.VisibilityOff) { app.scope.launch { app.library.setCategoryHidden(category.id, true) } },
        )) { menuCategory = null }
    }
    renamingChannel?.let { channel ->
        RenameDialog("Rename channel", channel.displayName, channel.name, { app.scope.launch { app.library.renameChannel(channel.id, it) } }) { renamingChannel = null }
    }
    renamingCategory?.let { category ->
        RenameDialog("Rename category", category.displayName, category.name, { app.scope.launch { app.library.renameCategory(category.id, it) } }) { renamingCategory = null }
    }
    guideFor?.let { channel ->
        ProgrammeSheet(channel, now, onLive = { play(channel) }, onCatchup = { onPlay(PlaybackItem.Catchup(channel, it)) }) { guideFor = null }
    }
}

@Composable
private fun NoChannels(
    selected: String,
    filtering: Boolean,
    playlists: List<Source>,
    syncing: Boolean,
    syncStep: String?,
    onShowAll: () -> Unit,
    onRetry: () -> Unit,
) {
    val error = playlists.firstNotNullOfOrNull { it.lastError }
    when {
        filtering -> EmptyState("No channels", "Hidden channels and categories are not listed.", action = "Show all channels", onAction = onShowAll)
        selected == FAVORITES -> EmptyState("No favorites yet", "Hold a channel to add it to your favorites.")
        selected == RECENT -> EmptyState("Nothing watched yet", "Channels you watch appear here, most recent first.")
        selected != ALL -> EmptyState("No channels", "Hidden channels and categories are not listed.", action = "Show all channels", onAction = onShowAll)
        syncing -> EmptyState("Loading channels…", syncStep ?: "The first refresh of a large playlist can take a minute.")
        error != null -> EmptyState("Couldn't load channels", error, action = "Retry", onAction = onRetry)
        playlists.none { it.lastSyncedAt != null } -> EmptyState("Not synced yet", "Pull down to refresh your playlists.", action = "Sync now", onAction = onRetry)
        else -> EmptyState("No channels", "Your playlists have no live channels.")
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelCard(
    channel: Channel,
    showNumber: Boolean,
    current: Program?,
    next: Program?,
    now: Instant,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenGuide: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val palette = AntennaPalette.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface1,
        border = BorderStroke(0.75.dp, palette.hairline),
        modifier = modifier
            .fillMaxWidth()
            .cinemaPressScale(interaction, pressedScale = 0.98f)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(interactionSource = interaction, indication = null, onLongClickLabel = "Channel options", onLongClick = onLongClick, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(60.dp, 46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface2),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    channel.displayName.take(2).uppercase(),
                    color = palette.inkTertiary,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                channel.logoURL?.let { LogoOver(it) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (showNumber && channel.number != null) {
                        Text("${channel.number}", color = palette.inkTertiary, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(
                        channel.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (channel.isFavorite) {
                        Icon(Icons.Filled.Star, "Favorite", Modifier.size(14.dp), tint = palette.accent)
                    }
                    if (channel.hasCatchup) {
                        Icon(Icons.Filled.History, "Catch-up available", Modifier.size(14.dp), tint = palette.inkTertiary)
                    }
                }
                if (current == null && next == null) {
                    Text("No guide information", color = palette.inkTertiary, style = MaterialTheme.typography.bodySmall)
                }
                current?.let { prog ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            prog.title,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        val leftSec = (prog.end.epochSecond - now.epochSecond).coerceAtLeast(0).toDouble()
                        Text(formatTimeLeft(leftSec).removeSuffix(" left"), color = palette.inkTertiary, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp))
                    }
                    Spacer(Modifier.height(2.dp))
                    ArtworkProgressBar(prog.progress(now).toFloat(), color = palette.accent)
                }
                next?.let {
                    Text(
                        "Next · ${clock(it.start)}  ${it.title}",
                        color = palette.inkTertiary,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onOpenGuide != null) {
                IconButton(onClick = onOpenGuide, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.CalendarViewDay, contentDescription = "Programmes", tint = palette.inkTertiary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun LogoOver(url: String) {
    var loaded by remember(url) { mutableStateOf(false) }
    val palette = AntennaPalette.colors
    Surface(Modifier.fillMaxSize(), color = if (loaded) palette.surface2 else Color.Transparent) {
        AsyncImage(url, null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit, onSuccess = { loaded = true })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveCategoryBrowserSheet(
    categories: List<Category>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = AntennaPalette.colors
    var q by remember { mutableStateOf("") }
    val filtered = remember(categories, q) {
        val term = q.trim().lowercase()
        if (term.isEmpty()) categories else categories.filter { it.displayName.lowercase().contains(term) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface1, contentColor = palette.inkPrimary) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Live Categories", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            CinemaSearchBar(q, { q = it }, "Filter categories")
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = ALL) {
                ListItem(
                    headlineContent = { Text("All channels", color = palette.inkPrimary) },
                    trailingContent = { if (selectedId == ALL) Icon(Icons.Filled.Check, null, tint = palette.accent) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(ALL) },
                )
            }
            items(filtered, key = { it.id }) { cat ->
                ListItem(
                    headlineContent = { Text(cat.displayName, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = if (cat.itemCount > 0) ({ Text("${cat.itemCount} channels", color = palette.inkSecondary) }) else null,
                    trailingContent = { if (selectedId == cat.id) Icon(Icons.Filled.Check, null, tint = palette.accent) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(cat.id) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgrammeSheet(channel: Channel, now: Instant, onLive: () -> Unit, onCatchup: (Program) -> Unit, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
    val palette = AntennaPalette.colors
    val programmes by produceState<List<Program>?>(null, channel.id) {
        val key = channel.epgKey
        val from = if (channel.hasCatchup) now.minusSeconds((channel.catchupDays ?: 1).coerceAtMost(7) * 86_400L) else now
        value = if (key == null) emptyList() else app.library.programs(listOf(key), from, now.plusSeconds(2 * 86_400))[key].orEmpty()
            .filter { it.end.isAfter(now) || channel.catchupAvailable(it, now) }
    }
    val list = rememberLazyListState()
    LaunchedEffect(programmes) {
        val first = programmes?.indexOfFirst { it.end.isAfter(now) } ?: -1
        if (first > 0) list.scrollToItem(first)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface1, contentColor = palette.inkPrimary) {
        Text(channel.displayName, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
        val all = programmes ?: return@ModalBottomSheet
        if (all.isEmpty()) {
            Text("No guide information", color = palette.inkSecondary, modifier = Modifier.padding(20.dp))
            return@ModalBottomSheet
        }
        val zone = ZoneId.systemDefault()
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            items(all.size, key = { all[it].stableKey }) { i ->
                val programme = all[i]
                val newDay = i == 0 || all[i - 1].start.atZone(zone).toLocalDate() != programme.start.atZone(zone).toLocalDate()
                if (newDay) {
                    Text(
                        day(programme.start).uppercase(),
                        Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp),
                        color = palette.accent,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                val live = programme.isLive(now)
                val archived = channel.catchupAvailable(programme, now)
                val action: (() -> Unit)? = when {
                    live -> ({ onDismiss(); onLive() })
                    archived -> ({ onDismiss(); onCatchup(programme) })
                    else -> null
                }
                ListItem(
                    overlineContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${clock(programme.start)}–${clock(programme.end)}", color = palette.inkSecondary)
                            if (live) CinemaBadge("On Now", palette.live)
                        }
                    },
                    headlineContent = { Text(programme.title, color = palette.inkPrimary) },
                    supportingContent = (programme.subtitle ?: programme.summary)?.let { text ->
                        { Text(text, color = palette.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    },
                    trailingContent = {
                        if (archived) {
                            IconButton(onClick = { onDismiss(); onCatchup(programme) }) {
                                Icon(Icons.Filled.Replay, if (live) "Play from start" else "Watch", tint = palette.accent)
                            }
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = if (live) palette.surface2 else Color.Transparent),
                    modifier = if (action != null) Modifier.clickable(onClick = action) else Modifier,
                )
            }
        }
    }
}
