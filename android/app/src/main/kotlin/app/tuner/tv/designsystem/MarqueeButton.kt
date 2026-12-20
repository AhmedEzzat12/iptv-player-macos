package app.tuner.tv.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.tv.material3.Icon
import androidx.tv.material3.Text

/** On artwork a resting control keeps the dark `material` and `on-art` text in both themes (`.mq-on-art`). */
@Composable
private fun buttonColors(selected: Boolean = false): ControlColors {
    val c = MarqueeTheme.colors
    return when {
        selected -> marqueeControlColors(rest = c.surface300)
        LocalOnArt.current -> marqueeControlColors(rest = MarqueeDarkColors.material, content = c.onArt)
        else -> marqueeControlColors(rest = c.material)
    }
}

/**
 * components/Button: a pill on translucent `material`, solid when focused. There's no primary variant: the button that
 * matters most comes first and takes the initial focus. `selected` marks the current choice in a group (a season, a
 * guide category) with the tabs' `surface-300` pill.
 */
@Composable
fun MarqueeButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, selected: Boolean = false, enabled: Boolean = true,
) {
    MarqueeSurface(onClick, modifier.semantics { role = Role.Button; if (selected) this.selected = true }.height(MarqueeSizes.button),
        MarqueeShapes.pill, colors = buttonColors(selected), enabled = enabled, glass = true) {
        Row(Modifier.fillMaxHeight().padding(horizontal = MarqueeSizes.buttonPadding), Arrangement.spacedBy(MarqueeDimens.space3), Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.size(MarqueeSizes.icon))
            Text(text, style = MarqueeTheme.type.headline, maxLines = 1)
        }
    }
}

/** The icon-only button; `label` is what TalkBack says. */
@Composable
fun MarqueeIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    MarqueeSurface(onClick, modifier.semantics { role = Role.Button; contentDescription = label }.size(MarqueeSizes.button),
        MarqueeShapes.pill, colors = buttonColors(), enabled = enabled, glass = true) {
        Icon(icon, null, Modifier.size(MarqueeSizes.icon).align(Alignment.Center))
    }
}
