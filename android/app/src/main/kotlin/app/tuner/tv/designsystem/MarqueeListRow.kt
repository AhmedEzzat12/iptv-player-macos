package app.tuner.tv.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text

/**
 * components/ListRow: one line in settings, menus and category lists.
 * - `value`: the setting's value, at the end; `chevron` when OK opens something.
 * - `checked`: a switch that OK toggles in place.
 * - `selected`: the open category or pane (`surface-300` while focus is elsewhere); `ticked`: the current choice in a
 *   menu, with a tick, or a blank of the same width when false.
 * - `dense`: 40 dp, for category lists only (AUDIT.md, D4).
 */
@Composable
fun MarqueeListRow(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, value: String? = null, chevron: Boolean = false,
    checked: Boolean? = null, selected: Boolean = false, ticked: Boolean? = null, dense: Boolean = false, enabled: Boolean = true, onLongClick: (() -> Unit)? = null,
) {
    val c = MarqueeTheme.colors
    val height = when { dense -> MarqueeSizes.rowDense; detail != null -> MarqueeSizes.rowWithDetail; else -> MarqueeSizes.row }
    MarqueeSurface(onClick, modifier.semantics {
        if (checked != null) { role = Role.Switch; toggleableState = if (checked) ToggleableState.On else ToggleableState.Off }
        if (selected || ticked == true) this.selected = true
    }.fillMaxWidth().height(height), MarqueeShapes.md, MarqueeScale.ROW, marqueeControlColors(if (selected) c.surface300 else Color.Transparent), onLongClick, enabled) { focused ->
        Row(Modifier.fillMaxSize().padding(horizontal = if (dense) MarqueeDimens.space4 else MarqueeDimens.space6),
            Arrangement.spacedBy(MarqueeDimens.space4), Alignment.CenterVertically) {
            val quiet = if (focused) LocalContentColor.current.copy(alpha = MarqueeOpacity.ON_FOCUS_MUTED) else c.inkMuted
            if (ticked != null) Box(Modifier.size(MarqueeSizes.rowIcon)) { if (ticked) Icon(Icons.Rounded.Check, null, Modifier.size(MarqueeSizes.rowIcon)) }
            Column(Modifier.weight(1f)) {
                Text(label, style = MarqueeTheme.type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail != null) Text(detail, color = quiet, style = MarqueeTheme.type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (value != null) Text(value, color = quiet, style = MarqueeTheme.type.callout, maxLines = 1)
            if (chevron) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(MarqueeSizes.rowIcon), tint = quiet)
            if (checked != null) Switch(checked, focused)
        }
    }
}

/** An "on" switch is `accent`; an off one needs a solid track on the focus fill, where `line` can't be seen. */
@Composable
private fun Switch(on: Boolean, focused: Boolean) {
    val c = MarqueeTheme.colors
    val at by animateFloatAsState(if (on) 1f else 0f, MarqueeTheme.motion.focus(), label = "switch")
    Box(Modifier.size(MarqueeSizes.switchWidth, MarqueeSizes.switchHeight).background(if (on) c.accent else if (focused) c.surface300 else c.line, MarqueeShapes.pill)
        .padding(MarqueeSizes.switchInset)) {
        Box(Modifier.graphicsLayer { translationX = at * (MarqueeSizes.switchWidth - MarqueeSizes.switchKnob - MarqueeSizes.switchInset * 2).toPx() }
            .size(MarqueeSizes.switchKnob).background(if (on) c.onAccent else c.ink, MarqueeShapes.pill))
    }
}
