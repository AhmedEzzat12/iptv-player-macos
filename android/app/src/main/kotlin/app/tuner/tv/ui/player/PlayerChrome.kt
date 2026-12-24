package app.tuner.tv.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.tuner.core.models.Program
import app.tuner.tv.designsystem.BadgeStyle
import app.tuner.tv.designsystem.MarqueeBadge
import app.tuner.tv.designsystem.MarqueeDarkColors
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeOnArt
import app.tuner.tv.designsystem.MarqueeOpacity
import app.tuner.tv.designsystem.MarqueeShapes
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.marqueeGlass
import app.tuner.player.PlaybackItem
import app.tuner.tv.ui.browse.fmtClock
import coil3.compose.AsyncImage
import java.time.Instant

/**
 * The player's controls, laid out like the Apple TV app's: a top bar (channel or show, and the clock) and a bottom
 * panel with the title, a progress bar (played, buffered, and the scrub target while seeking) and the times.
 * Live TV shows the channel, a LIVE badge and the programme on now with what's next.
 */
@Composable
fun PlayerChrome(
    item: PlaybackItem,
    position: Double,
    duration: Double,
    buffered: Double,
    scrubTo: Double?,
    liveNow: Program?,
    liveNext: Program?,
) {
    val c = MarqueeTheme.colors
    val dim = c.onArt.copy(alpha = MarqueeOpacity.ON_ART_MUTED)
    MarqueeOnArt {
        Box(Modifier.fillMaxSize()) {
            // Top bar
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(c.scrim.copy(alpha = 0.7f), Color.Transparent)))
                    .padding(start = MarqueeDimens.safeX, end = MarqueeDimens.safeX, top = MarqueeDimens.safeY, bottom = MarqueeDimens.space12),
                horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val channel = (item as? PlaybackItem.Live)?.channel ?: (item as? PlaybackItem.Catchup)?.channel
                if (channel?.logoURL != null) {
                    Box(Modifier.size(MarqueeSizes.playerLogoWidth, MarqueeSizes.playerLogoHeight)
                        .marqueeGlass(MarqueeShapes.sm, tint = MarqueeDarkColors.material, darkGlass = true), contentAlignment = Alignment.Center) {
                        AsyncImage(channel.logoURL, null, Modifier.fillMaxSize().padding(MarqueeDimens.space1), contentScale = ContentScale.Fit)
                    }
                }
                Text(
                    when (item) {
                        is PlaybackItem.Live -> listOfNotNull(item.channel.number?.toString(), item.channel.displayName).joinToString("  ")
                        is PlaybackItem.Catchup -> item.channel.displayName
                        is PlaybackItem.EpisodeItem -> item.series.name
                        is PlaybackItem.MovieItem -> ""
                    },
                    style = MarqueeTheme.type.title3, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(fmtClock(Instant.now()), style = MarqueeTheme.type.title3, color = dim)
            }

            // Bottom panel
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.scrim.copy(alpha = 0.6f), c.scrim)))
                    .padding(start = MarqueeDimens.safeX, end = MarqueeDimens.safeX, bottom = MarqueeDimens.safeY, top = MarqueeSizes.channelRow),
            ) {
                when (item) {
                    is PlaybackItem.Live -> LivePanel(liveNow, liveNext)
                    else -> VodPanel(item, position, duration, buffered, scrubTo)
                }
            }
        }
    }
}

@Composable
private fun VodPanel(item: PlaybackItem, position: Double, duration: Double, buffered: Double, scrubTo: Double?) {
    val c = MarqueeTheme.colors
    val dim = c.onArt.copy(alpha = MarqueeOpacity.ON_ART_MUTED)
    val eyebrow = when (item) {
        is PlaybackItem.EpisodeItem -> "Season ${item.episode.season}, Episode ${item.episode.number}"
        is PlaybackItem.MovieItem -> item.movie.year
        is PlaybackItem.Catchup -> "Catchup · ${fmtClock(item.program.start)}–${fmtClock(item.program.end)}"
        else -> null
    }
    eyebrow?.let { Text(it.uppercase(), style = MarqueeTheme.type.overline, color = dim) }
    Text(item.title, style = MarqueeTheme.type.title2, color = c.onArt, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(MarqueeDimens.space4))
    val shown = scrubTo ?: position
    ProgressBar(
        played = if (duration > 0) (shown / duration).toFloat() else 0f,
        buffered = if (duration > 0) (buffered / duration).toFloat() else 0f,
        thumb = scrubTo != null,
    )
    Spacer(Modifier.height(MarqueeDimens.space3))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(time(shown), style = MarqueeTheme.type.callout,
            color = if (scrubTo != null) c.accent else c.onArt, fontWeight = if (scrubTo != null) FontWeight.Bold else null)
        if (scrubTo != null) {
            val delta = scrubTo - position
            Text("   ${if (delta >= 0) "+" else "−"}${time(kotlin.math.abs(delta))}", style = MarqueeTheme.type.callout, color = dim)
        }
        Spacer(Modifier.weight(1f))
        Text("▼ Audio, subtitles and more", style = MarqueeTheme.type.caption, color = MarqueeDarkColors.inkSubtle)
        Spacer(Modifier.width(MarqueeDimens.space6))
        Text(if (duration > 0) "−" + time(duration - shown) else "", style = MarqueeTheme.type.callout, color = dim)
    }
}

@Composable
private fun LivePanel(now: Program?, next: Program?) {
    val c = MarqueeTheme.colors
    val dim = c.onArt.copy(alpha = MarqueeOpacity.ON_ART_MUTED)
    Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space3), verticalAlignment = Alignment.CenterVertically) {
        MarqueeBadge("Live", style = BadgeStyle.LIVE)
        if (now != null) {
            Text("${fmtClock(now.start)}–${fmtClock(now.end)}", style = MarqueeTheme.type.callout, color = dim)
        }
    }
    Spacer(Modifier.height(MarqueeDimens.space2))
    Text(now?.title ?: "No programme information", style = MarqueeTheme.type.title2,
        maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (now == null) dim else c.onArt)
    now?.subtitle?.let { Text(it, style = MarqueeTheme.type.body, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    Spacer(Modifier.height(MarqueeDimens.space4))
    if (now != null) ProgressBar(played = now.progress().toFloat(), buffered = 0f, thumb = false)
    Spacer(Modifier.height(MarqueeDimens.space3))
    Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4), verticalAlignment = Alignment.CenterVertically) {
        Text(next?.let { "Next · ${fmtClock(it.start)} ${it.title}" } ?: "", style = MarqueeTheme.type.callout, color = dim,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("▲▼ Channels · Hold OK for audio, subtitles and more", style = MarqueeTheme.type.caption, color = MarqueeDarkColors.inkSubtle)
    }
}

/** A rounded bar: track, buffered part, played part, and a thumb while scrubbing. */
@Composable
private fun ProgressBar(played: Float, buffered: Float, thumb: Boolean) {
    val onArt = MarqueeTheme.colors.onArt
    BoxWithConstraints(Modifier.fillMaxWidth().height(MarqueeSizes.scrubberThumb), contentAlignment = Alignment.CenterStart) {
        val w = maxWidth
        Box(Modifier.fillMaxWidth().height(MarqueeSizes.scrubber).clip(MarqueeShapes.pill).background(onArt.copy(alpha = 0.22f))) {
            Box(Modifier.fillMaxWidth(buffered.coerceIn(0f, 1f)).height(MarqueeSizes.scrubber).background(onArt.copy(alpha = 0.32f)))
            Box(Modifier.fillMaxWidth(played.coerceIn(0f, 1f)).height(MarqueeSizes.scrubber).background(onArt))
        }
        if (thumb) Box(Modifier.offset(x = w * played.coerceIn(0f, 1f) - MarqueeSizes.scrubberThumb / 2).size(MarqueeSizes.scrubberThumb)
            .background(onArt, MarqueeShapes.pill))
    }
}

/** Centre of the screen: a spinner while loading, a pause symbol while paused. */
@Composable
fun PlayerCenterIndicator(buffering: Boolean, paused: Boolean) {
    val c = MarqueeTheme.colors
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            buffering -> Spinner()
            paused -> Box(Modifier.size(MarqueeSizes.playerSymbol).marqueeGlass(MarqueeShapes.pill, tint = c.scrim.copy(alpha = 0.50f), darkGlass = true),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Pause, "Paused", Modifier.size(MarqueeSizes.playerIcon), tint = c.onArt)
            }
        }
    }
}

/** A brief play/pause flash in the centre when playback is toggled. */
@Composable
fun PlayPauseFlash(playing: Boolean) {
    val c = MarqueeTheme.colors
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(MarqueeSizes.playerSymbol).marqueeGlass(MarqueeShapes.pill, tint = c.scrim.copy(alpha = 0.50f), darkGlass = true),
            contentAlignment = Alignment.Center) {
            Icon(if (playing) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, Modifier.size(MarqueeSizes.playerIcon), tint = c.onArt)
        }
    }
}

@Composable
private fun Spinner() {
    val onArt = MarqueeTheme.colors.onArt
    val angle = if (MarqueeTheme.motion.reduced) 0f else rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "angle",
    ).value
    Canvas(Modifier.size(MarqueeSizes.playerSpinner)) {
        val stroke = MarqueeSizes.playerStroke.toPx()
        drawArc(onArt.copy(alpha = 0.2f), 0f, 360f, false, style = Stroke(stroke))
        drawArc(onArt, angle, 100f, false, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

fun time(seconds: Double): String {
    val s = seconds.toLong().coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
