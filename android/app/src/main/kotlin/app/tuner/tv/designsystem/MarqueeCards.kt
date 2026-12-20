package app.tuner.tv.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceScale
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage

/** Artwork with its title on `surface-200` until the picture has loaded: provider image servers often send nothing. */
@Composable
fun MarqueeArtwork(url: String?, title: String, modifier: Modifier = Modifier, fit: Boolean = false, titleLines: Int = 3) {
    var loaded by remember(url) { mutableStateOf(false) }
    Box(modifier.background(MarqueeTheme.colors.surface200), contentAlignment = Alignment.Center) {
        if (url == null || !loaded) Text(title, Modifier.padding(MarqueeDimens.space3), MarqueeTheme.colors.inkMuted, style = MarqueeTheme.type.callout,
            maxLines = titleLines, overflow = TextOverflow.Ellipsis)
        if (url != null) AsyncImage(url, null, if (fit) Modifier.fillMaxSize().padding(MarqueeDimens.space5) else Modifier.fillMaxSize(),
            contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, onSuccess = { loaded = true })
    }
}

/** The art of a card: lift, shadow, and a white sheen from the top left that fades in with focus. No border. */
@Composable
private fun CardArt(lift: FocusLift, interaction: MutableInteractionSource, width: Dp, height: Dp, label: String, onClick: () -> Unit,
                    onLongClick: (() -> Unit)?, content: @Composable BoxScope.() -> Unit) {
    Surface(onClick = onClick, onLongClick = onLongClick, interactionSource = interaction,
        // The caption sits outside the focusable art, so the art says everything (it said nothing before).
        modifier = Modifier.semantics { contentDescription = label }.size(width, height).focusLift(lift, MarqueeShapes.md, card = true),
        shape = ClickableSurfaceDefaults.shape(MarqueeShapes.md), scale = ClickableSurfaceScale.None, colors = transparentSurface()) {
        Box(Modifier.fillMaxSize().sheen(lift).clearAndSetSemantics { }) { MarqueeOnArt { content() } }
    }
}

/** bundle.css: `radial-gradient(120% 80% at 20% 0%, rgba(255,255,255,.22), transparent 55%)`. */
private fun Modifier.sheen(lift: FocusLift) = drawWithCache {
    val center = Offset(size.width * 0.2f, 0f)
    val radius = size.width * 1.2f * 0.55f
    val squash = size.height * 0.8f * 0.55f / radius
    val brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), center, radius)
    onDrawWithContent {
        drawContent()
        if (lift.focused > 0f) scale(1f, squash, center) { drawCircle(brush, radius, center, alpha = lift.focused) }
    }
}

@Composable
private fun Caption(title: String, meta: String?, modifier: Modifier) {
    Column(modifier.padding(top = MarqueeDimens.space3, bottom = MarqueeSizes.captionNudge).clearAndSetSemantics { }) {
        Text(title, color = MarqueeTheme.colors.ink, style = MarqueeTheme.type.headline, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // An empty line keeps every card in a row the same height.
        Text(meta.orEmpty(), color = MarqueeTheme.colors.inkMuted, style = MarqueeTheme.type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What TalkBack says for a card: "The Harbour, episode, 38 min left". */
private fun spoken(vararg parts: String?) = parts.filter { !it.isNullOrBlank() }.joinToString(", ")

/** components/PosterCard: 2:3 key art; the caption fades in only while it's focused. `kind` ("Movie") is for TalkBack. */
@Composable
fun MarqueePosterCard(title: String, imageURL: String?, meta: String?, kind: String, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val lift = rememberFocusLift(interaction, MarqueeScale.FOCUS)
    Column(Modifier.width(MarqueeSizes.posterWidth)) {
        CardArt(lift, interaction, MarqueeSizes.posterWidth, MarqueeSizes.posterHeight, spoken(title, kind, meta), onClick, onLongClick) {
            MarqueeArtwork(imageURL, title, Modifier.fillMaxSize(), titleLines = 5)
        }
        Caption(title, meta, Modifier.graphicsLayer {
            alpha = lerp(MarqueeOpacity.CAPTION_REST, 1f, lift.focused)
            translationY = lerp(-MarqueeDimens.space1.toPx(), MarqueeSizes.captionNudge.toPx(), lift.focused)
        })
    }
}

/**
 * components/LandscapeCard: 16:9 for episodes, Continue watching and channels, with its caption always showing.
 * `progress` is drawn in the art (`watched = false` for a live programme); `detail` adds a short description under the
 * caption (episodes); `status` is extra for TalkBack ("38 min left").
 */
@Composable
fun MarqueeLandscapeCard(
    title: String, meta: String?, imageURL: String?, progress: Float? = null, watched: Boolean = true, fitImage: Boolean = false,
    badge: String? = null, badgeStyle: BadgeStyle = BadgeStyle.NEW, detail: String? = null, status: String? = null,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val lift = rememberFocusLift(interaction, MarqueeScale.FOCUS)
    Column(Modifier.width(MarqueeSizes.landscapeWidth)) {
        CardArt(lift, interaction, MarqueeSizes.landscapeWidth, MarqueeSizes.landscapeHeight, spoken(title, meta, badge, status), onClick, onLongClick) {
            MarqueeArtwork(imageURL, title, Modifier.fillMaxSize(), fit = fitImage)
            if (badge != null) MarqueeBadge(badge, Modifier.align(Alignment.TopStart).padding(MarqueeDimens.space3), badgeStyle)
            if (progress != null) MarqueeProgress(progress, Modifier.align(Alignment.BottomStart).padding(MarqueeDimens.space3), watched)
        }
        Column(Modifier.graphicsLayer { translationY = lerp(0f, MarqueeSizes.captionNudge.toPx(), lift.focused) }) {
            Caption(title, meta, Modifier)
            if (detail != null) Text(detail, Modifier.padding(bottom = MarqueeSizes.captionNudge).clearAndSetSemantics { }, MarqueeTheme.colors.inkSubtle,
                style = MarqueeTheme.type.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
