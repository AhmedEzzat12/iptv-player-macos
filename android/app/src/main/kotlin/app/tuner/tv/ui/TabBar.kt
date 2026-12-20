package app.tuner.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeShelves
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeTab
import app.tuner.tv.designsystem.MarqueeTabs
import app.tuner.tv.designsystem.MarqueeTheme

/** What the pages and the top bar tell each other. */
@Stable
class TabBarState {
    /** The page has scrolled down into its shelves: the bar gets out of the way. */
    var pageScrolled by mutableStateOf(false)
    var hasFocus by mutableStateOf(false)
    /** Moves focus to the open section's tab. Set by the shell. */
    var focus: () -> Unit = {}
}

val LocalTabBar = staticCompositionLocalOf { TabBarState() }

/** Where a page's content starts: clear of the bar. */
val BelowTabBar: Dp = MarqueeDimens.safeY + MarqueeSizes.tabBar + MarqueeDimens.space5

/**
 * The sections, in a centred bar: Search (an icon) and the five browsing sections in one pill, Settings as an icon in
 * its own beside it, which keeps the pill to Marquee's six tabs. The bar is hidden while a page is scrolled down, and
 * shows again when it gets focus (Up from the first shelf, or Back).
 */
@OptIn(ExperimentalComposeUiApi::class) // focusProperties.enter
@Composable
fun TabBar(selected: Section, enabled: Boolean, requesters: Map<Section, FocusRequester>, onSelect: (Section) -> Unit, onDown: () -> Unit, modifier: Modifier = Modifier) {
    val bar = LocalTabBar.current
    val shown by animateFloatAsState(if (enabled && (bar.hasFocus || !bar.pageScrolled)) 1f else 0f, MarqueeTheme.motion.focus(), label = "tabs")
    Row(
        modifier.graphicsLayer { alpha = shown }.onFocusChanged { bar.hasFocus = it.hasFocus }
            .onPreviewKeyEvent { e ->
                // Down goes back to the page's remembered control, not to whatever is level with the tab.
                if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown) { onDown(); true } else false
            }
            // Entering the bar lands on the section that's open.
            .focusProperties { enter = { if (enabled) requesters.getValue(selected) else FocusRequester.Cancel } }.focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space2),
    ) {
        @Composable
        fun tab(section: Section) = MarqueeTab(stringResource(section.title), section == selected, { onSelect(section) },
            Modifier.focusRequester(requesters.getValue(section)).focusProperties { canFocus = enabled },
            icon = section.icon.takeIf { section == Section.Search || section == Section.Settings })
        MarqueeTabs { Section.entries.filter { it != Section.Settings }.forEach { tab(it) } }
        MarqueeTabs { tab(Section.Settings) }
    }
}

/** A section made of shelves: it starts below the bar, hides the bar once scrolled, and returns to its top with it. */
@Composable
fun ShelfPage(state: LazyListState = rememberLazyListState(), top: Dp = BelowTabBar, content: LazyListScope.() -> Unit) {
    val bar = LocalTabBar.current
    val scrolled by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0 } }
    LaunchedEffect(scrolled) { bar.pageScrolled = scrolled }
    DisposableEffect(bar) { onDispose { bar.pageScrolled = false } }
    LaunchedEffect(bar.hasFocus) { if (bar.hasFocus) state.animateScrollToItem(0) }
    MarqueeShelves(state = state, top = top, content = content)
}
