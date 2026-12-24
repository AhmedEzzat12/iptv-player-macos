package app.tuner.mobile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewDay
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

private fun scopeFor(key: String): Library.ChannelScope = when (key) {
    ALL -> Library.ChannelScope.All
    FAVORITES -> Library.ChannelScope.Favorites
    RECENT -> Library.ChannelScope.Recent
    else -> Library.ChannelScope.InCategory(key)
}

/**
 * Live TV as the iPhone shows it (LIV-1…LIV-6): a filter field, the categories as chips, and the channels with what's
 * on now and next. Tap plays full screen; a long press opens the channel's (or category's) menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScreen(onOpenSettings: () -> Unit, onAddPlaylist: (Source.Kind) -> Unit, onPlay: (PlaybackItem) -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val memory = app.screens
    val sources by rememberSources()
    var selected by rememberSaveable { mutableStateOf(ALL) }
    var filter by rememberSaveable { mutableStateOf("") }
    // Drawn at once from what this page last showed; null = the first list hasn't arrived yet.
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
        // The chosen category was hidden, or its playlist removed: back to every channel (LIV-4).
        if (selected !in setOf(ALL, FAVORITES, RECENT) && categories.none { it.id == selected }) selected = ALL
    }
    // What `channels` was loaded for: another category or filter starts at the top; the same one, reloaded, stays put.
    var shown by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(selected, filter, libraryRevision, guideRevision) {
        val query = filter.trim()
        val wanted = selected to query
        // Libraries have 20k+ channels: a query waits for a pause in the typing (LIV-3).
        if (query.isNotEmpty() && shown != wanted) delay(250)
        val loaded = app.library.channels(scopeFor(selected), search = query.ifEmpty { null })
        if (shown != null && shown != wanted) list.requestScrollToItem(0)
        shown = wanted
        channels = loaded
        if (query.isEmpty()) memory["live.channels.$selected"] = loaded
    }
    // Programmes for the rows around the ones on screen, in steps of 20, never for the whole library.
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

    fun play(channel: Channel) = onPlay(PlaybackItem.Live(channel, channels.orEmpty()))

    TabPage(R.string.nav_live, onOpenSettings) { modifier ->
        val playlists = sources
        if (playlists == null) { Box(modifier.fillMaxSize()); return@TabPage }
        if (playlists.isEmpty()) { Welcome(modifier, onAddPlaylist); return@TabPage }
        Column(modifier.fillMaxSize()) {
            OutlinedTextField(
                filter, { filter = it }, placeholder = { Text("Filter channels") }, singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (filter.isNotEmpty()) IconButton(onClick = { filter = "" }) { Icon(Icons.Filled.Close, "Clear") } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(ALL to "All", FAVORITES to "Favorites", RECENT to "Recent"), key = { it.first }) { (key, title) ->
                    CategoryChip(title, selected == key, onClick = { selected = key })
                }
                items(categories, key = { it.id }) { category ->
                    CategoryChip(category.displayName, selected == category.id, onClick = { selected = category.id }, onLongClick = { menuCategory = category })
                }
            }
            PullToRefreshBox(refreshing, onRefresh = {
                scope.launch {
                    refreshing = true
                    try { playlists.forEach { app.sync.sync(it.id) } } finally { refreshing = false }
                }
            }, modifier = Modifier.fillMaxSize()) {
                val rows = channels
                when {
                    rows == null -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text("Loading channels…")
                    }
                    rows.isEmpty() -> NoChannels(selected, filter.isNotBlank(), playlists) { selected = ALL; filter = "" }
                    else -> LazyColumn(Modifier.fillMaxSize(), state = list) {
                        items(rows, key = { it.id }) { channel ->
                            val guide = channel.epgKey?.let { programmes[it] }.orEmpty()
                            val current = guide.firstOrNull { it.isLive(now) }
                            val next = guide.firstOrNull { !it.start.isBefore(current?.end ?: now) && it != current }
                            ChannelRow(channel, current, next, now, onClick = { play(channel) }, onLongClick = { menuChannel = channel })
                        }
                    }
                }
            }
        }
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

/** Why the list is empty (LIV-5). */
@Composable
private fun NoChannels(selected: String, filtering: Boolean, playlists: List<Source>, onShowAll: () -> Unit) {
    val error = playlists.firstNotNullOfOrNull { it.lastError }
    when {
        filtering -> EmptyState("No channels", "Hidden channels and categories are not listed.", action = "Show all channels", onAction = onShowAll)
        selected == FAVORITES -> EmptyState("No favorites yet", "Hold a channel to add it to your favorites.")
        selected == RECENT -> EmptyState("Nothing watched yet", "Channels you watch appear here, most recent first.")
        selected != ALL -> EmptyState("No channels", "Hidden channels and categories are not listed.", action = "Show all channels", onAction = onShowAll)
        error != null -> EmptyState("No channels", error)
        playlists.none { it.lastSyncedAt != null } -> EmptyState("Loading channels…", "The first refresh of a large playlist can take a minute.")
        else -> EmptyState("No channels", "Your playlists have no live channels.")
    }
}

/** A filter chip that also takes a long press, which Material's doesn't. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryChip(title: String, selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (selected) colors.secondaryContainer else colors.surfaceContainerHigh,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        modifier = Modifier.clip(MaterialTheme.shapes.small)
            .combinedClickable(role = Role.Tab, onLongClickLabel = "Category options".takeIf { onLongClick != null }, onLongClick = onLongClick, onClick = onClick)
            .semantics { this.selected = selected },
    ) {
        Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp), Alignment.Center) { Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(channel: Channel, current: Program?, next: Program?, now: Instant, onClick: () -> Unit, onLongClick: () -> Unit) {
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().combinedClickable(onLongClickLabel = "Channel options", onLongClick = onLongClick, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        // Logos are drawn for dark or light screens alike: a neutral tile keeps both readable.
        Box(Modifier.size(64.dp, 48.dp).clip(MaterialTheme.shapes.small).then(Modifier), Alignment.Center) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerHighest) {}
            Text(channel.displayName.take(1).uppercase(), color = faint, style = MaterialTheme.typography.titleMedium)
            channel.logoURL?.let { LogoOver(it) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                channel.number?.let { Text("$it", color = faint, style = MaterialTheme.typography.labelMedium) }
                Text(channel.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (channel.isFavorite) Icon(Icons.Filled.Star, "Favorite", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            }
            if (current == null && next == null) Text("No guide information", color = faint, style = MaterialTheme.typography.bodySmall)
            current?.let {
                Text(it.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(progress = { it.progress(now).toFloat() }, modifier = Modifier.width(120.dp).padding(vertical = 2.dp), drawStopIndicator = {})
            }
            next?.let { Text("Next · ${clock(it.start)}  ${it.title}", color = faint, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** The logo over the channel's initial, which stays visible when there's no picture or it fails to load. */
@Composable
private fun LogoOver(url: String) {
    var loaded by remember(url) { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = if (loaded) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent) {
        AsyncImage(url, null, Modifier.fillMaxSize().padding(4.dp), onSuccess = { loaded = true })
    }
}

/** One channel's programmes: what's on and coming, and what can still be watched from the archive (LIV-8). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgrammeSheet(channel: Channel, now: Instant, onLive: () -> Unit, onCatchup: (Program) -> Unit, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(channel.displayName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        val all = programmes ?: return@ModalBottomSheet
        if (all.isEmpty()) { Text("No guide information", Modifier.padding(16.dp)); return@ModalBottomSheet }
        val zone = ZoneId.systemDefault()
        LazyColumn(state = list) {
            items(all.size, key = { all[it].stableKey }) { i ->
                val programme = all[i]
                val newDay = i == 0 || all[i - 1].start.atZone(zone).toLocalDate() != programme.start.atZone(zone).toLocalDate()
                if (newDay) Text(day(programme.start), Modifier.padding(start = 16.dp, top = 12.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                val live = programme.isLive(now)
                val archived = channel.catchupAvailable(programme, now)
                val action: (() -> Unit)? = when {
                    live -> ({ onDismiss(); onLive() })
                    archived -> ({ onDismiss(); onCatchup(programme) })
                    else -> null
                }
                ListItem(
                    overlineContent = { Text("${clock(programme.start)}–${clock(programme.end)}" + if (live) " · On now" else "") },
                    headlineContent = { Text(programme.title) },
                    supportingContent = (programme.subtitle ?: programme.summary)?.let { text -> { Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
                    trailingContent = {
                        if (archived) IconButton(onClick = { onDismiss(); onCatchup(programme) }) { Icon(Icons.Filled.Replay, if (live) "Play from start" else "Watch") }
                    },
                    colors = ListItemDefaults.colors(containerColor = if (live) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent),
                    modifier = if (action != null) Modifier.clickable(onClick = action) else Modifier,
                )
            }
        }
    }
}
