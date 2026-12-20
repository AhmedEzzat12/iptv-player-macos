package app.tuner.tv.designsystem

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import app.tuner.tv.ui.initialFocus
import app.tuner.tv.ui.rememberedFocus

/** Keeps the focused item at a fixed place, `at` from the start of the list, while content scrolls under it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun pinnedAt(at: Dp): BringIntoViewSpec {
    val px = with(LocalDensity.current) { at.toPx() }
    return remember(px) { object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - px
    } }
}

/**
 * Whatever takes focus inside this block, the page scrolls the block's top to the top of the safe area (`inset` below
 * the screen's edge): a hero shows whole, and a shelf comes up with its heading. Use inside `MarqueeShelves`.
 */
fun Modifier.pinnedToTop(inset: Dp = MarqueeDimens.safeY): Modifier = this then PinnedToTopElement(inset)

private data class PinnedToTopElement(val inset: Dp) : ModifierNodeElement<PinnedToTopNode>() {
    override fun create() = PinnedToTopNode(inset)
    override fun update(node: PinnedToTopNode) { node.inset = inset }
    override fun InspectorInfo.inspectableProperties() { name = "pinnedToTop" }
}

private class PinnedToTopNode(var inset: Dp) : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        val top = -with(requireDensity()) { inset.toPx() }
        bringIntoView { Rect(0f, top, 1f, top + 1f) }
    }
}

/** A page of shelves: every block in it marks itself `pinnedToTop`. Rows bring their own horizontal scrolling. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MarqueeShelves(modifier: Modifier = Modifier, state: LazyListState = rememberLazyListState(), top: Dp = MarqueeDimens.safeY, content: LazyListScope.() -> Unit) {
    CompositionLocalProvider(LocalBringIntoViewSpec provides pinnedAt(0.dp)) {
        // Room under the last shelf, so it can come up to the top like the others.
        LazyColumn(modifier.fillMaxSize(), state, PaddingValues(top = top, bottom = MarqueeSizes.posterHeight), content = content)
    }
}

/** A `title-3` heading at `safe-x`, with an optional quiet note after it ("3 episodes"). */
@Composable
fun MarqueeHeading(title: String, modifier: Modifier = Modifier, note: String? = null) {
    Row(modifier, Arrangement.spacedBy(MarqueeDimens.space3)) {
        Text(title, Modifier.alignByBaseline().semantics { heading() }, MarqueeTheme.colors.ink, style = MarqueeTheme.type.title3, maxLines = 1)
        if (note != null) Text(note, Modifier.alignByBaseline(), MarqueeTheme.colors.inkSubtle, style = MarqueeTheme.type.caption, maxLines = 1)
    }
}

/**
 * The gutter for a shelf of posters. With `space-5`, six 132 dp posters end exactly where the seventh would start at the
 * screen's edge, so nothing peeked (AUDIT.md, D2).
 */
val PosterGutter = MarqueeDimens.space4

/**
 * components/Shelf: a heading and one row of one kind of card. The focused card stays pinned at `safe-x` and the row
 * scrolls under it; the last card is cut off by the edge on purpose; coming back to the row returns to the same card.
 * `focusFirst` gives its first card the page's initial focus, once.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> MarqueeShelf(
    title: String?, items: List<T>, key: (T) -> String, modifier: Modifier = Modifier, gutter: Dp = MarqueeDimens.space5, focusFirst: Boolean = false, note: String? = null,
    /** Names the row in FocusMemory when it has no title of its own. */
    memoryKey: String = title.orEmpty(), content: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) return
    // The first card takes focus once, when the page first shows it. Keyed on the first item, it took focus again
    // whenever the row changed (Continue watching reorders after anything is watched, and Home reloads on every
    // database change) or the card scrolled back into view.
    var tookFocus by rememberSaveable { mutableStateOf(false) }
    Column(modifier.pinnedToTop().padding(bottom = MarqueeDimens.space8)) {
        if (title != null) MarqueeHeading(title, Modifier.padding(start = MarqueeDimens.safeX, end = MarqueeDimens.safeX, bottom = MarqueeDimens.space6), note)
        CompositionLocalProvider(LocalBringIntoViewSpec provides pinnedAt(MarqueeDimens.safeX)) {
            LazyRow(Modifier.focusRestorer(), horizontalArrangement = Arrangement.spacedBy(gutter), verticalAlignment = Alignment.Top,
                contentPadding = PaddingValues(horizontal = MarqueeDimens.safeX)) {
                items(items.size, key = { key(items[it]) }) { i ->
                    Box(Modifier.rememberedFocus("$memoryKey/${key(items[i])}")
                        .then(if (focusFirst && i == 0 && !tookFocus) Modifier.initialFocus().onFocusChanged { if (it.hasFocus) tookFocus = true } else Modifier)) { content(items[i]) }
                }
            }
        }
    }
}
