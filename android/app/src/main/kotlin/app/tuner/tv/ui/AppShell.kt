package app.tuner.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import app.tuner.core.models.CategoryKind
import app.tuner.player.PlaybackItem
import app.tuner.tv.app
import app.tuner.tv.designsystem.LocalMarqueeBackdrop
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.marqueeBackdropSource
import app.tuner.tv.designsystem.rememberMarqueeBackdrop
import app.tuner.tv.integration.HomeChannel
import app.tuner.tv.integration.WatchNext
import app.tuner.tv.ui.browse.FavoritesScreen
import app.tuner.tv.ui.browse.HomeScreen
import app.tuner.tv.ui.browse.LiveScreen
import app.tuner.tv.ui.browse.MovieDetailScreen
import app.tuner.tv.ui.browse.SearchScreen
import app.tuner.tv.ui.browse.SeriesDetailScreen
import app.tuner.tv.ui.browse.VodGridScreen
import app.tuner.tv.ui.player.PlayerScreen
import app.tuner.tv.ui.settings.AddPlaylistScreen
import app.tuner.tv.ui.settings.EditPlaylistScreen
import app.tuner.tv.ui.settings.PlaylistsScreen
import kotlinx.coroutines.launch

/** A page pushed on top of a section's top page. */
sealed class Page {
    data class MovieDetail(val id: String) : Page()
    data class SeriesDetail(val id: String) : Page()
    object AddPlaylist : Page()
    data class EditPlaylist(val id: String) : Page()
}

/**
 * The frame: the selected section with its own back stack, the top tab bar over it, and the full-screen player above
 * everything. Back pops a page, then goes to the tab bar, and only from there leaves the app. Up from a section's first
 * row goes to the bar too. Pages (a movie, a show, the playlist forms) take the whole screen, without the bar.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class) // focusProperties.enter
@Composable
fun AppShell() {
    var selected by rememberSaveable { mutableStateOf(Section.launch) }
    val stack = remember { mutableStateListOf<Page>() }
    var playing by remember { mutableStateOf<PlaybackItem?>(null) }
    val closeScope = androidx.compose.runtime.rememberCoroutineScope()
    var contentHasFocus by remember { mutableStateOf(false) }
    val bar = remember { TabBarState() }
    val focusManager = LocalFocusManager.current
    val tabFocus = remember { Section.entries.associateWith { FocusRequester() } }
    val contentFocus = remember { FocusRequester() }
    val sectionState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()


    val sectionFocus = remember { FocusRequester() }
    // The pushed page (a movie or show): closing the player over it returns focus here, and its restorer picks the
    // control that started playback. Asking the whole content for focus picked the hidden section first, which refuses
    // focus under a page, so nothing had focus and only Back worked.
    val pageFocus = remember { FocusRequester() }
    var returningFromPage by remember { mutableStateOf(false) }
    val focusMemory = remember { FocusMemory() }
    var savedKey by remember { mutableStateOf<String?>(null) }
    var returningFromPlayer by remember { mutableStateOf(false) }
    fun open(page: Page) {
        // Remember the exact card that opened the page (restored when the page closes).
        if (stack.isEmpty()) savedKey = focusMemory.lastKey
        // From here on only the page's own remembered controls (episode cards) count, so closing the player over the
        // page never sends focus to the hidden card under it.
        focusMemory.lastKey = null
        stack.add(page)
    }
    val play: (PlaybackItem) -> Unit = { playing = it }
    val app = LocalContext.current.app
    LaunchedEffect(Unit) {
        app.playRequests.collect { uri ->
            if (uri != null) {
                app.playRequests.value = null
                val page = HomeChannel.page(uri)
                if (page != null) { playing = null; stack.clear(); stack.add(page) }
                else WatchNext.resolve(app, uri)?.let { playing = it }
            }
        }
    }

    BackHandler(enabled = playing == null && (stack.isNotEmpty() || !bar.hasFocus)) {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else bar.focus()
    }
    bar.focus = { runCatching { tabFocus.getValue(selected).requestFocus() } }
    // Choosing a section moves focus into it (an empty one, with nothing to focus, leaves it on its tab). A new section's own
    // first focus (`initialFocus`: Search's field) goes first; the page only takes focus here if nothing did.
    var chose by remember { mutableStateOf(0) }
    fun choose(section: Section) { selected = section; stack.clear(); chose++ }
    LaunchedEffect(chose) {
        if (chose == 0) return@LaunchedEffect
        // initialFocus gets a few frames to place the section's own first focus before the page takes it.
        repeat(12) { withFrameNanos { }; if (contentHasFocus) return@LaunchedEffect }
        contentFocus.focusWhenReady()
    }
    val pageBackdrop = rememberMarqueeBackdrop()
    val tabBarActive = playing == null && stack.isEmpty() && (bar.hasFocus || !bar.pageScrolled)
    androidx.compose.runtime.CompositionLocalProvider(LocalFocusMemory provides focusMemory, LocalTabBar provides bar) { Box(Modifier.fillMaxSize()) {
        // Not drawn under the full-screen player (it was composited on every frame behind the video). A draw-time alpha
        // keeps the pages composed and focusable, so closing the player returns to the same card.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (playing != null) 0f else 1f }) {
            Box(
                Modifier.fillMaxSize().marqueeBackdropSource(pageBackdrop, active = tabBarActive).background(MarqueeTheme.colors.bg)
                    // Up with nothing above it on the page goes to the tab bar.
                    .onKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown || e.key != Key.DirectionUp) false
                        else {
                            if (!focusManager.moveFocus(FocusDirection.Up) && stack.isEmpty()) bar.focus()
                            true
                        }
                    }
                    .focusRequester(contentFocus).focusRestorer().focusGroup()
                    .onFocusChanged { contentHasFocus = it.hasFocus }

            ) {
                val page = stack.lastOrNull()
                // The section stays composed (hidden) under a pushed page, so Back lands on the card that opened the
                // page: disposing it lost the focus, and Back went to the top of Home (where OK then played the first
                // Continue Watching title). Focus can't wander into it while hidden (`enter` is cancelled).
                Box(
                    Modifier.fillMaxSize()
                        // Same modifiers in both states: adding/removing one recreated the focus nodes after it and lost
                        // the saved card.
                        .alpha(if (page != null) 0f else 1f)
                        .focusProperties { if (page != null) enter = { FocusRequester.Cancel } }
                        .focusRequester(sectionFocus).focusGroup()
                ) {
                    // Each section's state (search text, grid scroll) also survives switching sections.
                    // Pages of shelves run edge to edge and inset their own content; the others sit inside the page margins.
                    sectionState.SaveableStateProvider(selected.name) { when (selected) {
                        Section.Home -> HomeScreen(play, { open(Page.MovieDetail(it)) }, { open(Page.SeriesDetail(it)) }, { open(Page.AddPlaylist) })
                        Section.Live -> Box(Modifier.padding(SectionInsets)) { LiveScreen(play) }
                        Section.Movies -> Box(Modifier.padding(SectionInsets)) { VodGridScreen(CategoryKind.MOVIE) { open(Page.MovieDetail(it)) } }
                        Section.Shows -> Box(Modifier.padding(SectionInsets)) { VodGridScreen(CategoryKind.SERIES) { open(Page.SeriesDetail(it)) } }
                        Section.Favorites -> FavoritesScreen(play, { open(Page.MovieDetail(it)) }, { open(Page.SeriesDetail(it)) })
                        Section.Search -> SearchScreen(play, { open(Page.MovieDetail(it)) }, { open(Page.SeriesDetail(it)) })
                        Section.Settings -> Box(Modifier.padding(SectionInsets)) { PlaylistsScreen(onAdd = { open(Page.AddPlaylist) }, onEdit = { open(Page.EditPlaylist(it)) }) }
                    } }
                }
                // No background of its own: the hidden section underneath isn't drawn (alpha 0) and the page sits on the
                // frame's, so a full-screen fill fewer per frame.
                if (page != null) Box(Modifier.fillMaxSize().focusRequester(pageFocus).focusRestorer().focusGroup()) {
                    when (page) {
                        is Page.MovieDetail -> MovieDetailScreen(page.id, play)
                        is Page.SeriesDetail -> SeriesDetailScreen(page.id, play)
                        // Movie and show pages run their artwork edge to edge and inset their own content.
                        Page.AddPlaylist -> Box(Modifier.padding(PageInsets)) { AddPlaylistScreen(onDone = { stack.removeAt(stack.lastIndex) }) }
                        is Page.EditPlaylist -> Box(Modifier.padding(PageInsets)) { EditPlaylistScreen(page.id, onDone = { stack.removeAt(stack.lastIndex) }) }
                    }
                }
                // Back from the last page: focus returns to the section, whose restorer picks the card that opened it.
                LaunchedEffect(page == null) {
                    if (page == null && returningFromPage) {
                        returningFromPage = false
                        // The card that opened the page takes focus back (`rememberedFocus`); if it's gone, the section.
                        focusMemory.restore(savedKey, fallback = sectionFocus)
                    } else if (page != null) returningFromPage = true
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalMarqueeBackdrop provides pageBackdrop) {
                TabBar(selected, enabled = playing == null && stack.isEmpty(), tabFocus, ::choose, onDown = { runCatching { contentFocus.requestFocus() } },
                    Modifier.align(Alignment.TopCenter).padding(top = MarqueeDimens.safeY))
            }
        }
        playing?.let { item ->
            // A new title (e.g. from Google TV's Continue watching row) restarts the player rather than being ignored.
            // Closing: the row or card that started playback takes focus back while the player is still up, then the
            // player goes. Removed with focus inside, the player handed focus to the first focusable item on screen; on
            // Live TV that was "All Channels", whose focus selects it, so Back landed in a different set of channels.
            // (Asking the page for focus did the same: its restorer only knows the section, which starts at its top.)
            androidx.compose.runtime.key(item) { PlayerScreen(item, onGoToShow = { id ->
                // Go to Show from the player: its page, unless it's already the one under the player.
                playing = null
                if ((stack.lastOrNull() as? Page.SeriesDetail)?.id != id) open(Page.SeriesDetail(id))
            }, onClose = {
                closeScope.launch {
                    if (stack.isEmpty()) focusMemory.restore(focusMemory.lastKey, fallback = null)
                    playing = null
                }
            }) }
        }
        // Closing the player: back to the card that started it (as for pages), else the page. Started from a pushed page
        // (a movie or episode page), the remembered card is the hidden one under that page: focus goes back to the page
        // instead (its restorer picks the Play button), never into the hidden section.
        LaunchedEffect(playing == null) {
            if (playing == null && returningFromPlayer && stack.isNotEmpty()) {
                returningFromPlayer = false
                // The episode card that started playback, else the page (its restorer, then its first control).
                focusMemory.restore(focusMemory.lastKey, fallback = pageFocus)
            } else if (playing == null && returningFromPlayer) {
                returningFromPlayer = false
                // Usually the card already has focus (taken while the player was still up); this only checks.
                if (!contentHasFocus) focusMemory.restore(focusMemory.lastKey, fallback = contentFocus)
            } else if (playing != null) returningFromPlayer = true
        }
    } }


}

/** Inside the safe area: a page with the screen to itself. */
val PageInsets = PaddingValues(start = MarqueeDimens.safeX, end = MarqueeDimens.safeX, top = MarqueeDimens.safeY)
/** A section's content: the same, and below the tab bar. */
val SectionInsets = PaddingValues(start = MarqueeDimens.safeX, end = MarqueeDimens.safeX, top = BelowTabBar)
