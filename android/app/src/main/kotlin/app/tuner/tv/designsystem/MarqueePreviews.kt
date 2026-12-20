// Resting, focused and disabled states of every component, in both themes.
package app.tuner.tv.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider

private class Themes : PreviewParameterProvider<Boolean> { override val values = sequenceOf(true, false) }

@Composable
private fun Stage(dark: Boolean, content: @Composable () -> Unit) = MarqueeTheme(dark, reduceMotion = true) {
    Column(Modifier.fillMaxSize().background(MarqueeTheme.colors.bg).padding(MarqueeDimens.safeX, MarqueeDimens.safeY), Arrangement.spacedBy(MarqueeDimens.space6)) { content() }
}

@Composable private fun Focused(content: @Composable () -> Unit) = CompositionLocalProvider(LocalPreviewFocus provides true, content = content)

@Preview(name = "Buttons", device = Devices.TV_1080p)
@Composable
private fun ButtonsPreview(@PreviewParameter(Themes::class) dark: Boolean) = Stage(dark) {
    Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
        MarqueeButton("Play", {}, icon = Icons.Rounded.PlayArrow)
        Focused { MarqueeButton("Play", {}, icon = Icons.Rounded.PlayArrow) }
        MarqueeButton("Play", {}, icon = Icons.Rounded.PlayArrow, enabled = false)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
        MarqueeButton("Season 1", {}, selected = true)
        MarqueeIconButton(Icons.Rounded.Add, "Add to list", {})
        Focused { MarqueeIconButton(Icons.Rounded.Add, "Add to list", {}) }
        MarqueeIconButton(Icons.Rounded.Add, "Add to list", {}, enabled = false)
    }
    MarqueeTabs {
        MarqueeTab("Search", false, {}, icon = Icons.Rounded.Search)
        MarqueeTab("Home", true, {})
        Focused { MarqueeTab("Live TV", false, {}) }
        MarqueeTab("Movies", false, {})
    }
}

@Preview(name = "Cards", device = Devices.TV_1080p)
@Composable
private fun CardsPreview(@PreviewParameter(Themes::class) dark: Boolean) = Stage(dark) {
    Row(horizontalArrangement = Arrangement.spacedBy(PosterGutter)) {
        MarqueePosterCard("The Long Coast", null, "2025", "Movie") {}
        Focused { MarqueePosterCard("The Long Coast", null, "2025", "Movie") {} }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space5)) {
        MarqueeLandscapeCard("The Harbour", "38 min left", null, progress = 0.4f) {}
        Focused { MarqueeLandscapeCard("The Harbour", "38 min left", null, progress = 0.4f, badge = "Up next") {} }
        MarqueeLandscapeCard("Evening news", "News 1 · 18:00–19:00", null, progress = 0.6f, watched = false, badge = "Live", badgeStyle = BadgeStyle.LIVE) {}
    }
}

@Preview(name = "Rows and status", device = Devices.TV_1080p)
@Composable
private fun RowsPreview(@PreviewParameter(Themes::class) dark: Boolean) = Stage(dark) {
    Column(Modifier.width(MarqueeSizes.listWidth), Arrangement.spacedBy(MarqueeDimens.space1)) {
        MarqueeListRow("Live stream format", {}, value = "Automatic", chevron = true)
        Focused { MarqueeListRow("Automatic failover", {}, detail = "Try the channel in your other playlists", checked = true) }
        MarqueeListRow("Autoplay", {}, checked = false)
        MarqueeListRow("Not available", {}, checked = false, enabled = false)
        MarqueeListRow("Drama", {}, selected = true, dense = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space2)) {
        MarqueeBadge("4K")
        MarqueeBadge("Live", style = BadgeStyle.LIVE)
        MarqueeBadge("New", style = BadgeStyle.NEW)
    }
    MarqueeProgress(0.4f, Modifier.width(MarqueeSizes.landscapeWidth))
}

@Preview(name = "Hero", device = Devices.TV_1080p)
@Composable
private fun HeroPreview(@PreviewParameter(Themes::class) dark: Boolean) = MarqueeTheme(dark, reduceMotion = true) {
    Column(Modifier.fillMaxSize().background(MarqueeTheme.colors.bg)) {
        MarqueeHero("a", null, null, overlay = { HeroDots(5, 1) }) {
            HeroText("New season", "The Long Coast", null, "2025 · Drama · 2 seasons", "A ferry captain finds a letter that rewrites her family's past.")
            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
                Focused { MarqueeButton("Play", {}, icon = Icons.Rounded.PlayArrow) }
                MarqueeButton("More info", {})
            }
        }
    }
}
