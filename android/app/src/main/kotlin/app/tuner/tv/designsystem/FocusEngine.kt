package app.tuner.tv.designsystem

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceScale
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface

/** Shows controls as focused in previews, where nothing can take focus. */
internal val LocalPreviewFocus = staticCompositionLocalOf { false }

/**
 * Marquee's focus engine: how far a control is into its focused state, animated on Marquee's curve. TV Material's own
 * scale and glow aren't used: their timing is fixed (300 ms in, 500 ms out). The values are meant to be read while
 * drawing, so a focus change redraws two controls rather than recomposing them on every frame.
 */
@Stable
internal class FocusLift(private val focus: State<Float>, private val press: State<Float>, private val focusedScale: Float) {
    /** 0 at rest, 1 focused. */
    val focused: Float get() = focus.value
    val scale: Float get() = lerp(lerp(1f, focusedScale, focus.value), MarqueeScale.PRESS, press.value)
}

@Composable
internal fun rememberFocusLift(interaction: MutableInteractionSource, focusedScale: Float): FocusLift {
    val motion = MarqueeTheme.motion
    val focused = interaction.collectIsFocusedAsState().value || LocalPreviewFocus.current
    val pressed by interaction.collectIsPressedAsState()
    val focus = animateFloatAsState(if (focused) 1f else 0f, motion.focus(), label = "focus")
    val press = animateFloatAsState(if (pressed) 1f else 0f, motion.press(), label = "press")
    return remember(focus, press, focusedScale) { FocusLift(focus, press, focusedScale) }
}

/**
 * The lift: scale, and `shadow-focus` fading in under the shape. `shadow-rest` is drawn in the light theme only: on the
 * dark page it can't be seen, and drawing it under every card on screen costs a TV's GPU several milliseconds a frame.
 */
@Composable
internal fun Modifier.focusLift(lift: FocusLift, shape: Shape, card: Boolean = false, alpha: Float = 1f): Modifier {
    val elevation = MarqueeTheme.elevation
    val shadows = LocalGraphicsContext.current.shadowContext
    fun painter(s: MarqueeShadow) = shadows.createDropShadowPainter(shape, Shadow(radius = s.blur, color = s.color, offset = DpOffset(0.dp, s.offsetY)))
    val focus = remember(shadows, shape, elevation) { painter(elevation.focus) }
    val restVisible = card && !MarqueeTheme.colors.isDark
    val rest = remember(shadows, shape, elevation, restVisible) { if (restVisible) painter(elevation.rest) else null }
    return graphicsLayer {
        scaleX = lift.scale
        scaleY = lift.scale
        this.alpha = alpha
    }.drawBehind {
        val f = lift.focused
        if (rest != null && f < 1f) with(rest) { draw(size, alpha = 1f - f) }
        if (f > 0f) with(focus) { draw(size, alpha = f) }
    }
}

/** Fill and content colours of a control at rest and focused. */
data class ControlColors(val rest: Color, val content: Color, val focused: Color, val focusedContent: Color)

/** A control's colours here: `focus-surface` when focused, or `focus-on-art` on artwork. */
@Composable
fun marqueeControlColors(rest: Color = Color.Transparent, content: Color = MarqueeTheme.colors.ink): ControlColors {
    val c = MarqueeTheme.colors
    return if (LocalOnArt.current) ControlColors(rest, content, c.focusOnArt, c.onFocusOnArt) else ControlColors(rest, content, c.focusSurface, c.onFocus)
}

/**
 * Anything focusable that isn't a card: buttons, tabs, rows, guide cells. `content` is told whether it's on the focus
 * fill; LocalContentColor follows. The content colour flips once, when the fill is half-way, rather than recomposing
 * through the fade. Disabled controls do nothing but stay focusable, so the D-pad's path never jumps.
 * When `glass` is true (floating chrome: buttons, selected tabs), the resting state renders Liquid Glass (live blurred
 * backdrop on API 31+ when inside a `LocalMarqueeBackdrop`, convex sheen, and curved specular rim) and morphs smoothly
 * into solid `focus-surface` on focus.
 */
@Composable
fun MarqueeSurface(
    onClick: () -> Unit, modifier: Modifier = Modifier, shape: Shape = MarqueeShapes.md, focusedScale: Float = MarqueeScale.CONTROL,
    colors: ControlColors = marqueeControlColors(), onLongClick: (() -> Unit)? = null, enabled: Boolean = true, glass: Boolean = false,
    content: @Composable BoxScope.(onFocusFill: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val lift = rememberFocusLift(interaction, focusedScale)
    val onFocusFill by remember(lift) { derivedStateOf { lift.focused > 0.5f } }
    val isDarkGlass = MarqueeTheme.colors.isDark || LocalOnArt.current
    val source = if (glass) LocalMarqueeBackdrop.current else null
    val inPreview = LocalInspectionMode.current
    val supportsBlur = glass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !inPreview
    val blurLayer = if (supportsBlur) rememberGraphicsLayer() else null
    val density = LocalDensity.current
    val blurPx = with(density) { MarqueeSizes.glassBlur.toPx() }
    val rimPx = with(density) { MarqueeSizes.hairline.toPx() }
    val blurEffect = remember(blurPx, supportsBlur) { if (supportsBlur && blurPx > 0f) createLiquidBlurEffect(blurPx) else null }
    if (blurLayer != null && blurLayer.renderEffect != blurEffect) blurLayer.renderEffect = blurEffect
    var myPosition by remember { mutableStateOf(Offset.Unspecified) }

    Surface(
        onClick = { if (enabled) onClick() }, onLongClick = onLongClick?.takeIf { enabled }, interactionSource = interaction,
        modifier = modifier
            .then(if (glass) Modifier.onGloballyPositioned { if (it.isAttached) myPosition = it.positionInRoot() } else Modifier)
            .semantics { if (!enabled) disabled() }
            .focusLift(lift, shape, alpha = if (enabled) 1f else MarqueeOpacity.DISABLED)
            .drawBehind {
                if (glass) {
                    val f = lift.focused
                    if (f < 1f) {
                        drawLiquidGlass(shape, colors.rest, isDarkGlass, rimPx, blurPx, 1f - f, source, blurLayer, myPosition)
                    }
                    if (f > 0f) {
                        drawOutline(shape.createOutline(size, layoutDirection, this), colors.focused.copy(alpha = f))
                    }
                } else {
                    val fill = lerp(colors.rest, colors.focused, lift.focused)
                    if (fill.alpha > 0f) drawOutline(shape.createOutline(size, layoutDirection, this), fill)
                }
            },
        shape = ClickableSurfaceDefaults.shape(shape), scale = ClickableSurfaceScale.None, colors = transparentSurface(),
    ) {
        CompositionLocalProvider(LocalContentColor provides if (onFocusFill) colors.focusedContent else colors.content) { content(onFocusFill) }
    }
}

/** TV Material's surface draws nothing itself: the fill, scale and shadow are Marquee's. */
@Composable
internal fun transparentSurface() = ClickableSurfaceDefaults.colors(
    containerColor = Color.Transparent, focusedContainerColor = Color.Transparent, pressedContainerColor = Color.Transparent, disabledContainerColor = Color.Transparent,
)
