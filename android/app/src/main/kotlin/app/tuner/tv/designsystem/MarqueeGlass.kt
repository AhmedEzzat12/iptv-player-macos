package app.tuner.tv.designsystem

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Shared backdrop layer behind floating Liquid Glass chrome (top tab bar, buttons over hero artwork).
 * Recorded only while `active` is true so scrolling shelves or full-screen playback pay zero extra GPU cost.
 */
@Stable
class MarqueeBackdropState internal constructor(internal val layer: GraphicsLayer) {
    internal var position by mutableStateOf(Offset.Unspecified)
    internal var ready by mutableStateOf(false)
}

val LocalMarqueeBackdrop = staticCompositionLocalOf<MarqueeBackdropState?> { null }

@Composable
fun rememberMarqueeBackdrop(): MarqueeBackdropState {
    val layer = rememberGraphicsLayer()
    val state = remember(layer) { MarqueeBackdropState(layer) }
    DisposableEffect(state) { onDispose { state.ready = false } }
    return state
}

/**
 * Captures this subtree into `state` so floating `marqueeGlass` siblings above it can live-blur what sits behind them.
 * When `active` is false (or on API < 31 where backdrop RenderEffect isn't supported), draws directly with no recording.
 */
fun Modifier.marqueeBackdropSource(state: MarqueeBackdropState, active: Boolean = true): Modifier {
    if (!active || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        state.ready = false
        return this
    }
    return this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) state.position = coords.positionInRoot()
        }
        .drawWithContent {
            if (size.width >= 1f && size.height >= 1f && !state.layer.isReleased) {
                state.layer.record { this@drawWithContent.drawContent() }
                state.ready = true
                drawLayer(state.layer)
            } else {
                state.ready = false
                drawContent()
            }
        }
}

/**
 * Liquid Glass surface for floating chrome (top tab bar, dialogs, player panels, floating status pills):
 * - API 31+ with a `LocalMarqueeBackdrop`: live-blurred & softly saturated backdrop clipped to `shape`
 * - API 28–30 or surfaces without a Compose backdrop (e.g. over video SurfaceView): translucent `tint`
 * - Always paired with a convex inner lens sheen and a curved top-left-to-bottom-right specular rim.
 */
fun Modifier.marqueeGlass(
    shape: Shape,
    tint: Color? = null,
    blurRadius: Dp = MarqueeSizes.glassBlur,
    backdrop: MarqueeBackdropState? = null,
    darkGlass: Boolean? = null,
): Modifier = composed {
    val colors = MarqueeTheme.colors
    val onArt = LocalOnArt.current
    val isDark = darkGlass ?: (colors.isDark || onArt)
    val source = backdrop ?: LocalMarqueeBackdrop.current
    val inPreview = LocalInspectionMode.current
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !inPreview
    val blurLayer = if (supportsBlur) rememberGraphicsLayer() else null
    val blurPx = with(LocalDensity.current) { blurRadius.toPx() }
    val rimPx = with(LocalDensity.current) { MarqueeSizes.hairline.toPx() }
    var myPosition by remember { mutableStateOf(Offset.Unspecified) }

    val baseTint = tint ?: when {
        onArt -> MarqueeDarkColors.material
        else -> colors.material
    }

    val blurEffect = remember(blurPx, supportsBlur) {
        if (supportsBlur && blurPx > 0f) createLiquidBlurEffect(blurPx) else null
    }
    if (blurLayer != null && blurLayer.renderEffect != blurEffect) {
        blurLayer.renderEffect = blurEffect
    }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) myPosition = coords.positionInRoot()
        }
        .drawBehind {
            drawLiquidGlass(
                shape = shape,
                baseTint = baseTint,
                isDark = isDark,
                rimPx = rimPx,
                blurPx = blurPx,
                alpha = 1f,
                source = source,
                blurLayer = blurLayer,
                myPosition = myPosition,
            )
        }
}

/**
 * Draws the Liquid Glass material layers inside a `DrawScope`. Used both by `Modifier.marqueeGlass` and by
 * `MarqueeSurface` (where `alpha` fades smoothly from 1 at rest to 0 as the control focuses into `focus-surface`).
 */
internal fun DrawScope.drawLiquidGlass(
    shape: Shape,
    baseTint: Color,
    isDark: Boolean,
    rimPx: Float,
    blurPx: Float,
    alpha: Float,
    source: MarqueeBackdropState?,
    blurLayer: GraphicsLayer?,
    myPosition: Offset,
) {
    if (alpha <= 0.001f || size.width < 1f || size.height < 1f) return
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = outline.toPath()

    val hasLiveBlur = blurLayer != null && !blurLayer.isReleased &&
        source != null && source.ready && !source.layer.isReleased &&
        source.position != Offset.Unspecified && myPosition != Offset.Unspecified &&
        blurPx > 0f

    clipPath(path) {
        // 1. Live blurred & gently saturated backdrop (API 31+)
        if (hasLiveBlur) {
            val pad = blurPx.roundToInt()
            val w = (size.width.roundToInt() + pad * 2).coerceAtLeast(1)
            val h = (size.height.roundToInt() + pad * 2).coerceAtLeast(1)
            blurLayer.alpha = alpha
            blurLayer.record(IntSize(w, h)) {
                translate(
                    left = source.position.x - myPosition.x + pad,
                    top = source.position.y - myPosition.y + pad,
                ) {
                    drawLayer(source.layer)
                }
            }
            translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                drawLayer(blurLayer)
            }
        }

        // 2. Translucent glass tint (more translucent when live blur is active so backdrop colour glows through)
        val tintAlpha = if (hasLiveBlur) (baseTint.alpha * if (isDark) 0.62f else 0.72f) else baseTint.alpha
        drawRect(baseTint.copy(alpha = tintAlpha * alpha))

        // 3. Convex inner lens sheen: bright top catchlight + soft bottom internal reflection
        val sheen = if (isDark) {
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.16f * alpha),
                0.35f to Color.White.copy(alpha = 0.04f * alpha),
                0.55f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.06f * alpha),
            )
        } else {
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.52f * alpha),
                0.4f to Color.White.copy(alpha = 0.14f * alpha),
                0.6f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.22f * alpha),
            )
        }
        drawRect(sheen)
    }

    // 4. Curved specular rim highlight along the shape's edge
    val rimBrush = if (isDark) {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.42f * alpha),
            0.32f to Color.White.copy(alpha = 0.14f * alpha),
            0.68f to Color.White.copy(alpha = 0.08f * alpha),
            1f to Color.White.copy(alpha = 0.24f * alpha),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
    } else {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.90f * alpha),
            0.35f to Color.White.copy(alpha = 0.35f * alpha),
            0.70f to Color.Black.copy(alpha = 0.08f * alpha),
            1f to Color.White.copy(alpha = 0.60f * alpha),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
    }
    drawOutline(outline, brush = rimBrush, style = Stroke(width = rimPx))
}

internal fun createLiquidBlurEffect(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val blur = RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    // Gentle saturation boost behind the glass keeps colours vivid like iOS 26 Liquid Glass.
    val sat = ColorMatrix().apply { setSaturation(1.35f) }
    val tinted = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(sat), blur)
    return tinted.asComposeRenderEffect()
}

private fun Outline.toPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}
