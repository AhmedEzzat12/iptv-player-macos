package app.tuner.tv.ui.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.Channel
import app.tuner.core.models.Program
import app.tuner.data.Change
import app.tuner.data.Library
import app.tuner.tv.app
import app.tuner.tv.designsystem.MarqueeButton
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeEmpty
import app.tuner.tv.designsystem.MarqueeListRow
import app.tuner.tv.designsystem.MarqueeOpacity
import app.tuner.tv.designsystem.MarqueePageTitle
import app.tuner.tv.designsystem.MarqueeProgress
import app.tuner.tv.designsystem.MarqueeScale
import app.tuner.tv.designsystem.MarqueeShapes
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeSurface
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.marqueeControlColors
import app.tuner.tv.ui.FocusBleed
import app.tuner.tv.ui.ItemMenu
import app.tuner.tv.ui.MenuAction
import app.tuner.player.PlaybackItem
import app.tuner.tv.ui.RenameDialog
import app.tuner.tv.ui.TvDialog
import app.tuner.tv.ui.bleedStart
import app.tuner.tv.ui.focusWhenReady
import app.tuner.tv.ui.initialFocus
import app.tuner.shared.rememberScreenState
import app.tuner.tv.ui.rememberedFocus
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val DAY_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())

internal fun fmtClock(instant: Instant): String = TIME_FMT.withZone(ZoneId.systemDefault()).format(instant)
private fun fmtDayClock(instant: Instant): String = DAY_TIME_FMT.withZone(ZoneId.systemDefault()).format(instant)

/** Live TV: categories + channel list with Now/Next, plus the multi-channel TV Guide grid and catchup playback. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class) // focusProperties.enter
@Composable
fun LiveScreen(onPlay: (PlaybackItem) -> Unit, initial: Library.ChannelScope = Library.ChannelScope.All) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    // Lists start from what this page last showed (ScreenMemory), so coming back draws them at once.
    val memory = app.screens
    var groups by rememberScreenState("live.groups") { emptyList<Pair<String, Library.ChannelScope>>() }
    var selected by remember { mutableStateOf(initial) }
    var channels by remember { mutableStateOf(memory["live.channels.$initial"] ?: emptyList<Channel>()) }
    var programsByKey by remember { mutableStateOf(memory["live.programs.$initial"] ?: emptyMap<String, List<Program>>()) }
    var revision by remember { mutableStateOf(0) }
    var guideRevision by remember { mutableStateOf(0) }
    var showGrid by remember { mutableStateOf(false) }
    var inspected by remember { mutableStateOf<Pair<Channel, Program>?>(null) }
    // Long-press menus (favourite, hide, rename) and the rename dialog.
    var menuChannel by remember { mutableStateOf<Channel?>(null) }
    var menuCategory by remember { mutableStateOf<app.tuner.core.models.Category?>(null) }
    var renamingChannel by remember { mutableStateOf<Channel?>(null) }
    var renamingCategory by remember { mutableStateOf<app.tuner.core.models.Category?>(null) }
    var liveCategories by rememberScreenState("live.categories") { emptyMap<String, app.tuner.core.models.Category>() }
    var nowEpoch by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    // The guide's window start, rounded down to 30 minutes (it shows GUIDE_SPAN seconds from there).
    var windowStartEpoch by remember { mutableLongStateOf((System.currentTimeMillis() / 1000 / 1800) * 1800) }
    // The category focus rests on. Moving through the list switches category only once focus settles: every category
    // passed over used to load (and lay out) its channels, so going down the list stuttered at each step.
    var focusedScope by remember { mutableStateOf(initial) }
    LaunchedEffect(focusedScope) { if (focusedScope != selected) { delay(250); selected = focusedScope } }
    val channelList = rememberLazyListState()
    val guideList = rememberLazyListState()
    // Guide data is loaded for the channels around the ones on screen (in steps of 20 rows), not for the whole
    // category: "All Channels" asked for every channel's programmes at each change and every five minutes.
    val firstVisible by remember { derivedStateOf { (if (showGrid) guideList else channelList).firstVisibleItemIndex } }
    val programmeStep = firstVisible / 20
    var programmesFor by remember { mutableStateOf<Any?>(null) }

    LaunchedEffect(Unit) {
        app.database.changes.collect {
            if (it == Change.GUIDE) guideRevision++ else revision++
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowEpoch = System.currentTimeMillis() / 1000
        }
    }
    LaunchedEffect(revision) {
        groups = listOf("All channels" to Library.ChannelScope.All, "Favorites" to Library.ChannelScope.Favorites,
            "Recently watched" to Library.ChannelScope.Recent) +
            app.library.categories(CategoryKind.LIVE).also { cats -> liveCategories = cats.associateBy { it.id } }
                .map { it.displayName to Library.ChannelScope.InCategory(it.id) }
    }
    // The guide rows for channels around step `step` of `list` (keys asked for, programmes found).
    suspend fun programmesAround(list: List<Channel>, step: Int): Pair<Set<String>, Map<String, List<Program>>> {
        val start = ((step - 1) * 20).coerceIn(0, list.size)
        val end = ((step + 3) * 20).coerceIn(start, list.size)
        val keys = list.subList(start, end).mapNotNull { it.epgKey }.distinct()
        val from = if (showGrid) Instant.ofEpochSecond(windowStartEpoch) else Instant.ofEpochSecond(nowEpoch - 1800)
        val to = if (showGrid) Instant.ofEpochSecond(windowStartEpoch + GUIDE_SPAN) else Instant.ofEpochSecond(nowEpoch + 6 * 3600)
        return keys.toSet() to (if (keys.isEmpty()) emptyMap() else app.library.programs(keys, from, to))
    }
    fun programmesKey(list: List<Channel>) = listOf(System.identityHashCode(list), showGrid, windowStartEpoch, guideRevision)
    // Which category `channels` holds: a new one starts at the top.
    var channelsOf by remember { mutableStateOf(initial) }
    LaunchedEffect(selected, revision, guideRevision) {
        val list = app.library.channels(selected).also { memory["live.channels.$selected"] = it }
        val switched = channelsOf != selected
        // A new category's channels arrive with their first programmes, in one update and one layout pass with the
        // scroll back to the top: channels first, then programmes, then the scroll laid the list out three times (the
        // hitch when focus settled on a category).
        val (_, programmes) = programmesAround(list, if (switched) 0 else programmeStep)
        if (switched) { channelList.requestScrollToItem(0); guideList.requestScrollToItem(0); channelsOf = selected }
        channels = list
        programsByKey = programmes
        programmesFor = programmesKey(list)
    }
    LaunchedEffect(channels, guideRevision, windowStartEpoch, showGrid, nowEpoch / 300, programmeStep) {
        val (keys, loaded) = programmesAround(channels, programmeStep)
        // Rows loaded earlier for the same list, guide and window are kept as focus moves down the list.
        val loadedFor = programmesKey(channels)
        val sameList = programmesFor == loadedFor
        val updated = (if (sameList) programsByKey - keys.toSet() else emptyMap()) + loaded
        // Unchanged (most steps down a list without guide data): don't redraw every row mid-scroll.
        if (updated != programsByKey) programsByKey = updated
        programmesFor = loadedFor
        if (!showGrid) memory["live.programs.$selected"] = programsByKey
    }

    val categoryList = rememberLazyListState()
    val categoryFocus = remember { mutableMapOf<String, FocusRequester>() }
    fun groupKey(g: Pair<String, Library.ChannelScope>) = g.first + g.second
    var channelsHaveFocus by remember { mutableStateOf(false) }

    BackHandler(enabled = showGrid) { showGrid = false }
    BackHandler(enabled = !showGrid && channelsHaveFocus) {
        val key = groups.firstOrNull { it.second == selected }?.let(::groupKey)
        if (key != null) runCatching { categoryFocus[key]?.requestFocus() }
    }

    val now = Instant.ofEpochSecond(nowEpoch)

    Box(Modifier.fillMaxSize()) {
        if (showGrid) {
            GuideGridView(
                groups = groups,
                selected = selected,
                onSelectGroup = { selected = it; focusedScope = it },
                listState = guideList,
                channels = channels,
                programsByKey = programsByKey,
                now = now,
                windowStartEpoch = windowStartEpoch,
                onShiftWindow = { deltaSeconds ->
                    windowStartEpoch = if (deltaSeconds == 0L) (System.currentTimeMillis() / 1000 / 1800) * 1800 else windowStartEpoch + deltaSeconds
                },
                onCloseGrid = { showGrid = false },
                onPlay = onPlay,
                onInspect = { ch, p -> inspected = ch to p },
            )
        } else {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space6)) {
                Column(Modifier.width(MarqueeSizes.sideList).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
                    MarqueeButton("TV Guide", icon = Icons.Rounded.CalendarViewWeek, onClick = {
                        windowStartEpoch = (System.currentTimeMillis() / 1000 / 1800) * 1800
                        showGrid = true
                    })
                    // Left from the channels comes back to the selected category, not to whichever one is level with
                    // the channel (focus then rested there and switched to it). If it's scrolled out of the list, the
                    // usual search applies rather than focusing nothing.
                    LazyColumn(
                        Modifier.fillMaxSize().bleedStart()
                            .focusProperties {
                                enter = { direction ->
                                    val key = groups.firstOrNull { it.second == selected }?.let(::groupKey)
                                    if (direction == FocusDirection.Left && key != null && categoryList.layoutInfo.visibleItemsInfo.any { it.key == key })
                                        categoryFocus.getOrPut(key) { FocusRequester() } else FocusRequester.Default
                                }
                            }.focusGroup(),
                        state = categoryList, verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1),
                        contentPadding = PaddingValues(start = FocusBleed, top = MarqueeDimens.space1, bottom = MarqueeDimens.space12),
                    ) {
                        items(groups, key = ::groupKey) { group ->
                            val (name, grpScope) = group
                            MarqueeListRow(
                                name,
                                onClick = { selected = grpScope; focusedScope = grpScope },
                                modifier = Modifier.focusRequester(categoryFocus.getOrPut(groupKey(group)) { FocusRequester() })
                                    .initialFocus(enabled = grpScope == initial).onFocusChanged { if (it.isFocused) focusedScope = grpScope },
                                selected = grpScope == selected,
                                dense = true,
                                onLongClick = { (grpScope as? Library.ChannelScope.InCategory)?.let { menuCategory = liveCategories[it.id] } },
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight().onFocusChanged { channelsHaveFocus = it.hasFocus }) {
                    if (channels.isEmpty()) {
                        MarqueeEmpty(if (groups.size <= 3) "No channels yet" else "No channels here",
                            if (groups.size <= 3) "Add a playlist in Settings to watch live TV." else null)
                    } else {
                        val firstChannel = remember { FocusRequester() }
                        LazyColumn(
                            Modifier.fillMaxSize().bleedStart().focusRestorer(firstChannel), state = channelList,
                            verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space2),
                            contentPadding = PaddingValues(start = FocusBleed, top = MarqueeDimens.space1, bottom = MarqueeDimens.space12, end = MarqueeDimens.space1),
                        ) {
                            items(channels, key = { it.id }) { ch ->
                                val progs = ch.epgKey?.let { programsByKey[it] }.orEmpty()
                                val current = progs.firstOrNull { it.isLive(now) }
                                val next = progs.firstOrNull { !it.start.isBefore(current?.end ?: now) && it != current }
                                ChannelRow(ch, current, next, now, onClick = { onPlay(PlaybackItem.Live(ch, channels)) }, onLongClick = { menuChannel = ch },
                                    modifier = Modifier.rememberedFocus(ch.id).then(if (ch.id == channels.first().id) Modifier.focusRequester(firstChannel) else Modifier))
                            }
                        }
                    }
                }
            }
        }

        menuChannel?.let { ch ->
            ItemMenu(ch.displayName, listOf(
                MenuAction(if (ch.isFavorite) "Remove from favorites" else "Add to favorites") { scope.launch { app.library.setFavorite(ch.id, !ch.isFavorite) } },
                MenuAction("Rename…") { renamingChannel = ch },
                MenuAction("Hide channel") { scope.launch { app.library.setChannelHidden(ch.id, true) } },
            )) { menuChannel = null }
        }
        menuCategory?.let { cat ->
            ItemMenu(cat.displayName, listOf(
                MenuAction("Rename…") { renamingCategory = cat },
                MenuAction("Hide category") { scope.launch { app.library.setCategoryHidden(cat.id, true); selected = Library.ChannelScope.All } },
            )) { menuCategory = null }
        }
        renamingChannel?.let { ch ->
            RenameDialog("Rename channel", ch.alias ?: "", ch.name, onSave = { scope.launch { app.library.renameChannel(ch.id, it) } }) { renamingChannel = null }
        }
        renamingCategory?.let { cat ->
            RenameDialog("Rename category", cat.alias ?: "", cat.name, onSave = { scope.launch { app.library.renameCategory(cat.id, it) } }) { renamingCategory = null }
        }

        inspected?.let { (ch, prog) ->
            // Same rule as the Apple guide: started, and still inside the channel's archive (so a live programme can start over).
            val canCatchup = ch.catchupAvailable(prog, now)
            TvDialog(onDismiss = { inspected = null }, width = MarqueeSizes.detailTextWidth + MarqueeDimens.space6 * 2) {
                Text("${ch.displayName} · ${fmtDayClock(prog.start)}–${fmtClock(prog.end)}".uppercase(),
                    style = MarqueeTheme.type.overline, color = MarqueeTheme.colors.inkMuted)
                Spacer(Modifier.height(MarqueeDimens.space2))
                Text(prog.title, style = MarqueeTheme.type.title2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                prog.subtitle?.let {
                    Spacer(Modifier.height(MarqueeDimens.space1))
                    Text(it, style = MarqueeTheme.type.callout, color = MarqueeTheme.colors.inkMuted)
                }
                prog.summary?.let {
                    Spacer(Modifier.height(MarqueeDimens.space3))
                    Text(it, style = MarqueeTheme.type.body, color = MarqueeTheme.colors.inkMuted, maxLines = 5, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(MarqueeDimens.space6))
                Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
                    if (canCatchup) {
                        MarqueeButton(if (prog.isLive(now)) "Start over" else "Play catchup", icon = Icons.Rounded.Replay,
                            onClick = { inspected = null; onPlay(PlaybackItem.Catchup(ch, prog)) }, modifier = Modifier.initialFocus(prog.stableKey))
                    }
                    MarqueeButton("Watch live", icon = Icons.Rounded.PlayArrow, onClick = { inspected = null; onPlay(PlaybackItem.Live(ch, channels)) },
                        modifier = if (!canCatchup) Modifier.initialFocus(prog.stableKey) else Modifier)
                }
            }
        }
    }
}

/**
 * One channel: its logo on a tile, number and name, the programme on now with its progress, and what's next. Quiet
 * until focused, then `focus-surface` with `on-focus` text (the inline progress bar follows `on-focus` there so it
 * stays visible on the light fill).
 */
@Composable
private fun ChannelRow(ch: Channel, current: Program?, next: Program?, now: Instant, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MarqueeTheme.colors
    MarqueeSurface(
        onClick = onClick, onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().height(MarqueeSizes.channelRow),
        shape = MarqueeShapes.md, focusedScale = MarqueeScale.ROW,
        colors = marqueeControlColors(Color.Transparent),
    ) { focused ->
        val muted = if (focused) LocalContentColor.current.copy(alpha = MarqueeOpacity.ON_FOCUS_MUTED) else c.inkMuted
        val subtle = if (focused) LocalContentColor.current.copy(alpha = MarqueeOpacity.ON_FOCUS_MUTED) else c.inkSubtle
        Row(Modifier.fillMaxSize().padding(horizontal = MarqueeDimens.space3), Arrangement.spacedBy(MarqueeDimens.space4), Alignment.CenterVertically) {
            Box(Modifier.size(MarqueeSizes.channelLogoWidth, MarqueeSizes.channelLogoHeight).background(c.surface200, MarqueeShapes.md), contentAlignment = Alignment.Center) {
                if (ch.logoURL != null) AsyncImage(ch.logoURL, null, Modifier.fillMaxSize().padding(MarqueeDimens.space2), contentScale = ContentScale.Fit)
                else Text(ch.number?.toString() ?: ch.displayName.take(2), style = MarqueeTheme.type.callout, color = c.inkMuted)
            }
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space2), verticalAlignment = Alignment.CenterVertically) {
                    ch.number?.let { Text("$it", style = MarqueeTheme.type.callout, color = muted) }
                    Text(ch.displayName, style = MarqueeTheme.type.headline, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (ch.isFavorite) Icon(Icons.Rounded.Star, "Favorite", Modifier.size(MarqueeSizes.rowIcon), tint = if (focused) LocalContentColor.current else c.accent)
                }
                if (current != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space3), verticalAlignment = Alignment.CenterVertically) {
                        Text(current.title, style = MarqueeTheme.type.callout, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = muted, modifier = Modifier.weight(1f, fill = false))
                        Box(Modifier.width(MarqueeSizes.inlineProgress)) {
                            MarqueeProgress(current.progress(now).toFloat(), watched = false, color = if (focused) LocalContentColor.current else null)
                        }
                    }
                }
                if (next != null) Text("Next · ${fmtClock(next.start)} ${next.title}", style = MarqueeTheme.type.caption, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = subtle)
                if (current == null && next == null) Text("No programme information", style = MarqueeTheme.type.caption, color = subtle)
            }
            if (ch.hasCatchup) Icon(Icons.Rounded.History, "Catchup", Modifier.size(MarqueeSizes.rowIcon), tint = muted)
        }
    }
}

/** How much of the day the guide shows at once: 90 minutes fit the screen beside the channel column. */
private const val GUIDE_SPAN = 5400L
private const val GUIDE_STEP = 1800L

/** A programme to focus once the guide's window has moved: the one on `channelId` that covers `epoch`. */
private data class GuideFocus(val channelId: String, val epoch: Long)

/**
 * The TV Guide: one timeline shared by every row, sized to fit the screen, so programmes line up with the time ruler
 * and with each other, and Up/Down lands on what's on at the same time on the next channel. Right from a row's last
 * programme (or Left from its first, when the window is ahead of now) moves the window by 30 minutes and focuses the
 * next (or previous) programme. Each row used to scroll sideways on its own over a timeline twice the screen's width,
 * so moving right on one channel slid it out of line with the ruler and the rows around it.
 */
@Composable
private fun GuideGridView(
    groups: List<Pair<String, Library.ChannelScope>>,
    selected: Library.ChannelScope,
    onSelectGroup: (Library.ChannelScope) -> Unit,
    listState: LazyListState,
    channels: List<Channel>,
    programsByKey: Map<String, List<Program>>,
    now: Instant,
    windowStartEpoch: Long,
    onShiftWindow: (Long) -> Unit,
    onCloseGrid: () -> Unit,
    onPlay: (PlaybackItem) -> Unit,
    onInspect: (Channel, Program) -> Unit,
) {
    val c = MarqueeTheme.colors
    val windowEnd = windowStartEpoch + GUIDE_SPAN
    var pendingFocus by remember { mutableStateOf<GuideFocus?>(null) }
    val nowSlot = now.epochSecond / GUIDE_STEP * GUIDE_STEP
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4), verticalAlignment = Alignment.CenterVertically) {
                MarqueePageTitle("TV Guide")
                MarqueeButton("Channels list", onClick = onCloseGrid)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space3), verticalAlignment = Alignment.CenterVertically) {
                MarqueeButton("Earlier", onClick = { onShiftWindow(-3600) })
                MarqueeButton("Now", onClick = { onShiftWindow(0) })
                MarqueeButton("Later", onClick = { onShiftWindow(3600) })
            }
        }
        Spacer(Modifier.height(MarqueeDimens.space2))
        LazyRow(Modifier.bleedStart(), horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space2),
            contentPadding = PaddingValues(vertical = MarqueeDimens.space2, horizontal = FocusBleed)) {
            items(groups, key = { it.first + it.second }) { (name, grpScope) ->
                MarqueeButton(name, onClick = { onSelectGroup(grpScope) }, selected = grpScope == selected)
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val timeline = maxWidth - MarqueeSizes.guideChannel - MarqueeDimens.space3
            val perSecond = timeline / GUIDE_SPAN.toFloat()
            Column(Modifier.fillMaxSize()) {
                // Time ruler: a tick every 30 minutes, and where "now" falls.
                Row(Modifier.fillMaxWidth().height(MarqueeSizes.guideRuler), verticalAlignment = Alignment.CenterVertically) {
                    Text(fmtDayClock(Instant.ofEpochSecond(windowStartEpoch)), Modifier.width(MarqueeSizes.guideChannel + MarqueeDimens.space3),
                        color = c.accent, style = MarqueeTheme.type.callout)
                    Box(Modifier.width(timeline).fillMaxHeight()) {
                        var tick = windowStartEpoch
                        while (tick < windowEnd) {
                            Text(fmtClock(Instant.ofEpochSecond(tick)), Modifier.offset(x = perSecond * (tick - windowStartEpoch).toFloat()).align(Alignment.CenterStart),
                                color = c.inkMuted, style = MarqueeTheme.type.callout)
                            tick += GUIDE_STEP
                        }
                    }
                }
                if (channels.isEmpty()) {
                    MarqueeEmpty("No channels in this category.")
                } else {
                    LazyColumn(Modifier.fillMaxSize(), state = listState, verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space2),
                        contentPadding = PaddingValues(top = MarqueeDimens.space2, bottom = MarqueeDimens.space8)) {
                        itemsIndexed(channels, key = { _, ch -> ch.id }) { index, ch ->
                            val progs = ch.epgKey?.let { programsByKey[it] }.orEmpty().filter { it.end.epochSecond > windowStartEpoch && it.start.epochSecond < windowEnd }
                            Row(Modifier.fillMaxWidth().height(MarqueeSizes.guideRow), verticalAlignment = Alignment.CenterVertically) {
                                GuideCell(onClick = { onPlay(PlaybackItem.Live(ch, channels)) }, modifier = Modifier.width(MarqueeSizes.guideChannel).fillMaxHeight(),
                                    focusedScale = MarqueeScale.ROW) { _ ->
                                    Row(Modifier.fillMaxSize().padding(horizontal = MarqueeDimens.space3), Arrangement.spacedBy(MarqueeDimens.space2), Alignment.CenterVertically) {
                                        if (ch.logoURL != null) {
                                            AsyncImage(ch.logoURL, null, Modifier.size(MarqueeSizes.guideLogoWidth, MarqueeSizes.guideLogoHeight), contentScale = ContentScale.Fit)
                                        }
                                        Text((ch.number?.let { "$it " } ?: "") + ch.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            style = MarqueeTheme.type.body)
                                    }
                                }
                                Spacer(Modifier.width(MarqueeDimens.space3))
                                Box(Modifier.width(timeline).fillMaxHeight()) {
                                    if (progs.isEmpty()) {
                                        GuideCell(onClick = { onPlay(PlaybackItem.Live(ch, channels)) }, modifier = Modifier.fillMaxSize()
                                            .initialFocus(enabled = index == 0), quiet = true) { focused ->
                                            Box(Modifier.fillMaxSize().padding(horizontal = MarqueeDimens.space4), contentAlignment = Alignment.CenterStart) {
                                                Text("No programme information", style = MarqueeTheme.type.caption,
                                                    color = if (focused) LocalContentColor.current.copy(alpha = MarqueeOpacity.ON_FOCUS_MUTED) else c.inkSubtle)
                                            }
                                        }
                                    }
                                    progs.forEachIndexed { i, p ->
                                        val from = maxOf(p.start.epochSecond, windowStartEpoch)
                                        val to = minOf(p.end.epochSecond, windowEnd)
                                        val live = p.isLive(now)
                                        val pastCatchup = p.end.isBefore(now) && ch.catchupAvailable(p, now)
                                        val requester = remember { FocusRequester() }
                                        val target = pendingFocus
                                        if (target != null && target.channelId == ch.id && target.epoch >= p.start.epochSecond && target.epoch < p.end.epochSecond) {
                                            LaunchedEffect(target) { requester.focusWhenReady(); pendingFocus = null }
                                        }
                                        GuideCell(
                                            onClick = {
                                                when {
                                                    live -> onPlay(PlaybackItem.Live(ch, channels))
                                                    pastCatchup -> onPlay(PlaybackItem.Catchup(ch, p))
                                                    else -> onInspect(ch, p)
                                                }
                                            },
                                            onLongClick = { onInspect(ch, p) },
                                            modifier = Modifier.offset(x = perSecond * (from - windowStartEpoch).toFloat())
                                                .width((perSecond * (to - from).toFloat() - MarqueeDimens.space1).coerceAtLeast(MarqueeDimens.space2)).fillMaxHeight()
                                                .focusRequester(requester)
                                                .initialFocus(enabled = index == 0 && live)
                                                .onPreviewKeyEvent { e ->
                                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                                    when {
                                                        // Right from the last programme in view: 30 minutes later, focus on what follows.
                                                        e.key == Key.DirectionRight && i == progs.lastIndex && p.end.epochSecond >= windowEnd -> {
                                                            pendingFocus = GuideFocus(ch.id, p.end.epochSecond); onShiftWindow(GUIDE_STEP); true
                                                        }
                                                        // Left from the first, when the window is ahead of now: 30 minutes earlier.
                                                        e.key == Key.DirectionLeft && i == 0 && windowStartEpoch > nowSlot && p.start.epochSecond <= windowStartEpoch -> {
                                                            pendingFocus = GuideFocus(ch.id, windowStartEpoch - 1); onShiftWindow(-GUIDE_STEP); true
                                                        }
                                                        else -> false
                                                    }
                                                },
                                            quiet = !live,
                                        ) { focused ->
                                            val muted = if (focused) LocalContentColor.current.copy(alpha = MarqueeOpacity.ON_FOCUS_MUTED) else c.inkMuted
                                            Box(Modifier.fillMaxSize()) {
                                                Column(Modifier.fillMaxSize().padding(horizontal = MarqueeDimens.space3, vertical = MarqueeDimens.space2),
                                                    verticalArrangement = Arrangement.SpaceBetween) {
                                                    Text(p.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MarqueeTheme.type.callout)
                                                    Text("${fmtClock(p.start)}–${fmtClock(p.end)}" + if (pastCatchup) " · Catchup" else "", maxLines = 1,
                                                        style = MarqueeTheme.type.caption, color = muted)
                                                }
                                                if (live) MarqueeProgress(p.progress(now).toFloat(), Modifier.align(Alignment.BottomStart),
                                                    watched = false, color = if (focused) LocalContentColor.current else null)
                                            }
                                        }
                                    }
                                    // Now, as a line through the row.
                                    if (now.epochSecond in windowStartEpoch until windowEnd) {
                                        Box(Modifier.offset(x = perSecond * (now.epochSecond - windowStartEpoch).toFloat()).width(MarqueeSizes.guideNow).fillMaxHeight()
                                            .background(c.accent))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A guide cell: `surface-200` when live, `surface-100` otherwise, and `focus-surface` with `on-focus` text when focused. */
@Composable
private fun GuideCell(onClick: () -> Unit, modifier: Modifier, onLongClick: (() -> Unit)? = null, quiet: Boolean = false, focusedScale: Float = 1f,
                      content: @Composable BoxScope.(onFocusFill: Boolean) -> Unit) {
    val c = MarqueeTheme.colors
    MarqueeSurface(
        onClick = onClick, onLongClick = onLongClick, modifier = modifier,
        shape = MarqueeShapes.md, focusedScale = focusedScale,
        colors = marqueeControlColors(if (quiet) c.surface100 else c.surface200),
    ) { focused -> Box(Modifier.fillMaxSize()) { content(focused) } }
}
