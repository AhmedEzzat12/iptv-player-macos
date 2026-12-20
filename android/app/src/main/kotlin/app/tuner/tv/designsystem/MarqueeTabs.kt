package app.tuner.tv.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.tv.material3.Icon
import androidx.tv.material3.Text

/** One Liquid Glass pill of the top bar, holding `MarqueeTab`s (live-blurred on API 31+ with specular rim). */
@Composable
fun MarqueeTabs(modifier: Modifier = Modifier, tabs: @Composable RowScope.() -> Unit) {
    Row(modifier.height(MarqueeSizes.tabBar).marqueeGlass(MarqueeShapes.pill).padding(MarqueeSizes.tabBarPadding),
        Arrangement.spacedBy(MarqueeDimens.space1), Alignment.CenterVertically) {
        // The outer pill already live-blurs the page; inner tabs draw a crisp glass lens without blurring twice.
        CompositionLocalProvider(LocalMarqueeBackdrop provides null) { tabs() }
    }
}

/**
 * components/Tabs: selected (the page you're on, `surface-300` lens) is separate from focused (`focus-surface`).
 * Left and Right only move focus; OK selects. With `icon`, the label is for TalkBack only.
 */
@Composable
fun MarqueeTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = MarqueeTheme.colors
    MarqueeSurface(onClick, modifier.semantics { role = Role.Tab; this.selected = selected; if (icon != null) contentDescription = label }.height(MarqueeSizes.tab),
        MarqueeShapes.pill, colors = marqueeControlColors(if (selected) c.surface300 else Color.Transparent, if (selected) c.ink else c.inkMuted), glass = selected) {
        Row(Modifier.fillMaxHeight().padding(horizontal = if (icon != null) MarqueeDimens.space2 else MarqueeSizes.tabPadding), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.size(MarqueeSizes.icon))
            else Text(label, style = MarqueeTheme.type.headline.copy(fontSize = MarqueeTheme.type.body.fontSize), maxLines = 1)
        }
    }
}
