package app.tuner.tv.ui

import android.os.Build
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.Text
import app.tuner.tv.designsystem.MarqueeButton
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeFieldBox
import app.tuner.tv.designsystem.MarqueeListRow
import app.tuner.tv.designsystem.MarqueeShapes
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.fieldText
import app.tuner.tv.designsystem.marqueeGlass
import kotlin.math.roundToInt

/**
 * A modal panel in its own window. The old overlays were drawn inside the page, so the D-pad could leave them for the
 * cards underneath (or reach the sidebar), and every screen needed its own Back handling for them. A dialog window
 * keeps focus inside, takes Back itself (`onDismiss`), and gives focus back to the control that opened it on close.
 */
@Composable
fun TvDialog(onDismiss: () -> Unit, width: Dp = MarqueeSizes.listWidth + MarqueeDimens.space6 * 2, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // On Android 12+ (API 31+), ask the window compositor to blur the app screen behind the Liquid Glass dialog.
        val view = LocalView.current
        val blurPx = with(LocalDensity.current) { MarqueeSizes.glassBlur.toPx().roundToInt() }
        SideEffect {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (view.parent as? DialogWindowProvider)?.window?.let { w ->
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply { blurBehindRadius = blurPx }
                }
            }
        }
        // OK only counts once it's pressed afresh inside the dialog. A long-press menu opens while OK is still held: the
        // remote keeps repeating the press and then releases it, and that tail of the same press reached the first row
        // (Resume, Play) and chose it, so letting go of OK closed the menu before anything could be picked.
        var armed by remember { mutableStateOf(false) }
        Column(Modifier.width(width).marqueeGlass(MarqueeShapes.xl, tint = MarqueeTheme.colors.surface100.copy(alpha = 0.84f)).padding(MarqueeDimens.space6)
            .onPreviewKeyEvent { e ->
                val ok = e.nativeKeyEvent.keyCode.let { it == KeyEvent.KEYCODE_DPAD_CENTER || it == KeyEvent.KEYCODE_ENTER || it == KeyEvent.KEYCODE_NUMPAD_ENTER }
                when {
                    !ok || armed -> false
                    e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0 -> { armed = true; false }
                    else -> true // a repeat or the release of the press that opened the dialog
                }
            }, content = content)
    }
}

/** A dialog's title and an optional line under it. */
@Composable
fun ColumnScope.DialogTitle(title: String, detail: String? = null) {
    Column(Modifier.padding(bottom = MarqueeDimens.space5), Arrangement.spacedBy(MarqueeDimens.space2)) {
        Text(title, Modifier.semantics { heading() }, style = MarqueeTheme.type.title3, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail != null) Text(detail, color = MarqueeTheme.colors.inkMuted, style = MarqueeTheme.type.body)
    }
}

/** One action in a long-press menu. */
data class MenuAction(val title: String, val run: () -> Unit)

/**
 * The long-press menu for a channel, category or title (the Apple apps' context menu): a title and a list of actions.
 * Picking an action closes the menu first; Back or Cancel closes it.
 */
@Composable
fun ItemMenu(title: String, actions: List<MenuAction>, onDismiss: () -> Unit) {
    TvDialog(onDismiss) {
        DialogTitle(title)
        Column(verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1)) {
            actions.forEachIndexed { i, action ->
                MarqueeListRow(action.title, onClick = { onDismiss(); action.run() }, modifier = Modifier.initialFocus(title, enabled = i == 0))
            }
            MarqueeListRow("Cancel", onClick = onDismiss)
        }
    }
}

/** Asks before something that can't be undone (removing a playlist). Cancel has focus, so a stray OK is harmless. */
@Composable
fun ConfirmDialog(title: String, detail: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    TvDialog(onDismiss) {
        DialogTitle(title, detail)
        Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
            MarqueeButton(confirm, onClick = { onDismiss(); onConfirm() })
            MarqueeButton("Cancel", onClick = onDismiss, modifier = Modifier.initialFocus(title))
        }
    }
}

/** Rename a channel or category; an empty name goes back to the provider's. */
@Composable
fun RenameDialog(title: String, current: String, original: String, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    var focused by remember { mutableStateOf(false) }
    TvDialog(onDismiss, width = MarqueeSizes.fieldWidth) {
        DialogTitle(title, "Leave empty to use the provider's name, “$original”.")
        MarqueeFieldBox(focused, Modifier.padding(bottom = MarqueeDimens.space6)) {
            BasicTextField(
                text, { text = it }, singleLine = true,
                textStyle = fieldText(focused), cursorBrush = SolidColor(fieldText(focused).color),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(text); onDismiss() }),
                modifier = Modifier.fillMaxWidth().initialFocus(title).onFocusChanged { focused = it.isFocused },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
            MarqueeButton("Save", onClick = { onSave(text); onDismiss() })
            MarqueeButton("Cancel", onClick = onDismiss)
        }
    }
}
