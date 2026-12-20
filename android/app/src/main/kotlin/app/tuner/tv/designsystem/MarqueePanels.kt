// What this app needs and Marquee has no component for, made from its tokens (AUDIT.md, D3 and D5).
package app.tuner.tv.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Error
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text

/** A full-screen page's title (`title-2`). */
@Composable
fun MarqueePageTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, MarqueeTheme.colors.ink, style = MarqueeTheme.type.title2, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** A panel lifted off the page: a playlist, About. */
@Composable
fun MarqueePanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.background(MarqueeTheme.colors.surface100, MarqueeShapes.lg).padding(MarqueeDimens.space6), Arrangement.spacedBy(MarqueeDimens.space2), content = content)
}

/** Nothing to show, and what to do about it. */
@Composable
fun MarqueeEmpty(text: String, detail: String? = null) {
    Box(Modifier.fillMaxSize().padding(horizontal = MarqueeDimens.safeX), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space2)) {
            Text(text, color = MarqueeTheme.colors.ink, style = MarqueeTheme.type.title3, textAlign = TextAlign.Center)
            if (detail != null) Text(detail, color = MarqueeTheme.colors.inkMuted, style = MarqueeTheme.type.body, textAlign = TextAlign.Center)
        }
    }
}

/** A problem: plain `ink` with an icon. `live` red is for live and recording only, and there's no error colour. */
@Composable
fun MarqueeNotice(text: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Rounded.Error) {
    Row(modifier, Arrangement.spacedBy(MarqueeDimens.space2)) {
        Icon(icon, "Problem", Modifier.size(MarqueeSizes.icon), tint = MarqueeTheme.colors.ink)
        Text(text, color = MarqueeTheme.colors.ink, style = MarqueeTheme.type.body, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The box of a text field (the caller brings the field itself, as `inner`): `focus-surface` while it has focus, like
 * every other control. The field's text style and cursor come from `fieldText`.
 */
@Composable
fun MarqueeFieldBox(focused: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, placeholder: String? = null, inner: @Composable () -> Unit) {
    val c = MarqueeTheme.colors
    Row(modifier.fillMaxWidth().height(MarqueeSizes.field).background(if (focused) c.focusSurface else c.surface200, MarqueeShapes.md).padding(horizontal = MarqueeDimens.space6),
        Arrangement.spacedBy(MarqueeDimens.space3), Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, Modifier.size(MarqueeSizes.icon), tint = if (focused) c.onFocus else c.inkMuted)
        Box(Modifier.weight(1f)) {
            if (placeholder != null) Text(placeholder, color = if (focused) c.onFocus.copy(alpha = MarqueeOpacity.ON_FOCUS_MUTED) else c.inkSubtle,
                style = MarqueeTheme.type.title3.copy(fontWeight = MarqueeTheme.type.body.fontWeight), maxLines = 1, overflow = TextOverflow.Ellipsis)
            inner()
        }
    }
}

/** The text style of a field in a `MarqueeFieldBox`; its colour is also the cursor's. */
@Composable
fun fieldText(focused: Boolean) = MarqueeTheme.type.title3.copy(fontWeight = MarqueeTheme.type.body.fontWeight,
    color = if (focused) MarqueeTheme.colors.onFocus else MarqueeTheme.colors.ink)
