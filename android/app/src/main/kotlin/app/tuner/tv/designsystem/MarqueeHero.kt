package app.tuner.tv.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * An image request that shows the picture at once instead of fading it in (the app's default). Each frame of a fade
 * redraws the whole screen on TV GPUs, and inside a cached layer it re-renders that layer too.
 */
@Composable
private fun rememberNoFade(url: String): ImageRequest {
    val context = LocalPlatformContext.current
    return remember(url) { ImageRequest.Builder(context).data(url).crossfade(false).build() }
}

/**
 * The hero's artwork and scrim. With no wide artwork, the poster stands whole on the right (stretched across the
 * screen it was a blurry crop). Picture and scrims render once into an offscreen layer, so each frame composites one
 * textured quad: TV GPUs redraw the whole screen every frame, and those fills made every Home frame take 80–100 ms.
 */
@Composable
private fun HeroArt(backdrop: String?, poster: String?) {
    val c = MarqueeTheme.colors
    Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.background(c.artless())) {
        if (backdrop != null) AsyncImage(rememberNoFade(backdrop), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.horizontalGradient(0f to c.scrim, 0.45f to c.scrim.copy(alpha = 0.45f), 0.7f to c.scrim.copy(alpha = 0f)))
            drawRect(Brush.verticalGradient(0.5f to c.scrim.copy(alpha = 0f), 1f to c.scrim))
        })
        if (backdrop == null && poster != null) AsyncImage(rememberNoFade(poster), null,
            Modifier.align(Alignment.CenterEnd).padding(end = MarqueeDimens.safeX, top = MarqueeDimens.space12, bottom = MarqueeDimens.space12).fillMaxHeight()
                .aspectRatio(MarqueeSizes.posterWidth / MarqueeSizes.posterHeight).clip(MarqueeShapes.lg), contentScale = ContentScale.Crop)
    }
}

/** What's behind the text when a title has no picture: dark in both themes, like the art it stands in for. */
private fun MarqueeColors.artless(): Color = MarqueeDarkColors.bg

/** The title block over artwork: eyebrow, title art or name, details, synopsis. Nothing here takes focus. */
@Composable
fun HeroText(overline: String, title: String, titleArt: String?, meta: String, synopsis: String?, titleStyle: TextStyle = MarqueeTypography.hero,
             width: Dp = MarqueeSizes.heroTextWidth, synopsisLines: Int = 2) {
    val muted = MarqueeTheme.colors.onArt.copy(alpha = MarqueeOpacity.ON_ART_MUTED)
    Column(Modifier.widthIn(max = width), Arrangement.spacedBy(MarqueeDimens.space3)) {
        Text(overline.uppercase(), color = muted, style = MarqueeTheme.type.overline)
        if (titleArt != null) AsyncImage(rememberNoFade(titleArt), title, Modifier.height(MarqueeSizes.titleArt).widthIn(max = MarqueeSizes.titleArtWidth),
            contentScale = ContentScale.Fit, alignment = Alignment.BottomStart)
        else Text(title, Modifier.semantics { heading() }, style = titleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (meta.isNotEmpty()) Text(meta, color = muted, style = MarqueeTheme.type.callout, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // About what the lines can show: laying out a whole provider plot cost 2–3 ms on the TV.
        if (!synopsis.isNullOrBlank()) Text(synopsis.take(SYNOPSIS_CHARS), color = muted, style = MarqueeTheme.type.body, maxLines = synopsisLines, overflow = TextOverflow.Ellipsis)
    }
}

private const val SYNOPSIS_CHARS = 320

/**
 * components/Hero: full-width key art under a scrim, with `content` (a `HeroText` and the actions, Play first) in the
 * lower left. `artKey` names the title the art belongs to: a new one dissolves in.
 */
@Composable
fun MarqueeHero(artKey: String, backdrop: String?, poster: String?, modifier: Modifier = Modifier, overlay: @Composable BoxScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val reduced = MarqueeTheme.motion.reduced
    val heroBackdrop = rememberMarqueeBackdrop()
    Box(modifier.fillMaxWidth().height(MarqueeSizes.hero)) {
        // Each title's art keeps its own cached layer, so a dissolve only changes two layers' alpha; the wrapper
        // exposes it to floating Liquid Glass buttons over the hero.
        Box(Modifier.fillMaxSize().marqueeBackdropSource(heroBackdrop)) {
            Crossfade(Triple(artKey, backdrop, poster), animationSpec = if (reduced) snap() else tween(MarqueeMotion.HERO_FADE_MS), label = "hero") { (_, b, p) -> HeroArt(b, p) }
        }
        CompositionLocalProvider(LocalMarqueeBackdrop provides heroBackdrop) {
            MarqueeOnArt {
                Column(Modifier.align(Alignment.BottomStart).padding(start = MarqueeDimens.safeX, end = MarqueeDimens.safeX, bottom = MarqueeSizes.heroTextBottom),
                    Arrangement.spacedBy(MarqueeDimens.space5), content = content)
                overlay()
            }
        }
    }
}

/** Which of the hero's titles is showing: the current dot is a wider pill. */
@Composable
fun BoxScope.HeroDots(count: Int, index: Int) {
    val ink = MarqueeTheme.colors.onArt
    Row(Modifier.align(Alignment.BottomEnd).padding(end = MarqueeDimens.safeX, bottom = MarqueeSizes.heroTextBottom)
        .semantics { contentDescription = "${index + 1} of $count" }, Arrangement.spacedBy(MarqueeDimens.space2)) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == index) MarqueeSizes.heroDotCurrent else MarqueeSizes.heroDot, MarqueeTheme.motion.focus(), label = "dot")
            Box(Modifier.size(width, MarqueeSizes.heroDot).background(ink.copy(alpha = if (i == index) 1f else 0.4f), MarqueeShapes.pill))
        }
    }
}
