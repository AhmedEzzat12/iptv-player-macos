package app.tuner.tv.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.tv.material3.Text

enum class BadgeStyle {
    /** A fact: 4K, HDR, a rating. */
    OUTLINED,
    /** Live or recording, nothing else. */
    LIVE,
    /** At most one on a card. */
    NEW,
}

/** components/Badge: a small tag in capitals. */
@Composable
fun MarqueeBadge(text: String, modifier: Modifier = Modifier, style: BadgeStyle = BadgeStyle.OUTLINED) {
    val c = MarqueeTheme.colors
    val ink = when (style) { BadgeStyle.OUTLINED -> if (LocalOnArt.current) c.onArt else c.inkMuted; BadgeStyle.LIVE -> c.onLive; BadgeStyle.NEW -> c.onAccent }
    val box = when (style) {
        BadgeStyle.OUTLINED -> Modifier.border(MarqueeSizes.hairline, if (LocalOnArt.current) c.onArt.copy(alpha = 0.4f) else c.line, MarqueeShapes.sm)
        BadgeStyle.LIVE -> Modifier.background(c.live, MarqueeShapes.sm)
        BadgeStyle.NEW -> Modifier.background(c.accent, MarqueeShapes.sm)
    }
    Row(modifier.height(MarqueeSizes.badge).then(box).padding(horizontal = MarqueeDimens.space2), Arrangement.spacedBy(MarqueeDimens.space1), Alignment.CenterVertically) {
        if (style == BadgeStyle.LIVE) Box(Modifier.size(MarqueeSizes.badgeDot).background(ink, MarqueeShapes.pill))
        Text(text.uppercase(), style = MarqueeTheme.type.badge, color = ink, maxLines = 1)
    }
}

/** The range where a watched bar shows: hardly started or all but finished titles have none. */
private val WatchedRange = 0.02f..0.95f

/**
 * components/Progress: a 4 dp pill. On artwork it's `on-art` over a translucent track. `watched` hides it below 2% and
 * above 95%; a live programme's progress (time, not viewing) always shows. `color` is for a bar on a focused row.
 */
@Composable
fun MarqueeProgress(fraction: Float, modifier: Modifier = Modifier, watched: Boolean = true, color: Color? = null) {
    if (watched && fraction !in WatchedRange) { Spacer(modifier.height(MarqueeSizes.progress)); return }
    val c = MarqueeTheme.colors
    val onArt = LocalOnArt.current
    val fill = color ?: if (onArt) c.onArt else c.accent
    val track = color?.copy(alpha = 0.2f) ?: if (onArt) c.onArt.copy(alpha = 0.3f) else c.line
    val value = fraction.coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(MarqueeSizes.progress).semantics { progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f) }.drawBehind {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = round)
        if (value > 0f) drawRoundRect(fill, size = Size((size.width * value).coerceAtLeast(size.height), size.height), cornerRadius = round)
    })
}
