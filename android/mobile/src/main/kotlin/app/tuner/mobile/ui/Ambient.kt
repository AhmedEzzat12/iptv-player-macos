package app.tuner.mobile.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tuner.core.metadata.ArtworkPalette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts and caches the dominant darkened hue from artwork URLs so heroes, detail pages, and On Now cards
 * adapt smoothly to what's on screen (port of `Sources/Tuner/Views/Common/Ambient.swift`).
 */
object AmbientColorCache {
    private val known = object : LinkedHashMap<String, ArtworkPalette.RGB?>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkPalette.RGB?>?): Boolean = size > 500
    }

    suspend fun colorFor(context: Context, urls: List<String?>): Color? {
        for (raw in urls) {
            val url = raw?.trim()?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) } ?: continue
            val cached = synchronized(known) { if (known.containsKey(url)) true to known[url] else false to null }
            if (cached.first) return cached.second?.toComposeColor()

            val result = runCatching {
                SingletonImageLoader.get(context).execute(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(64, 64)
                        .allowHardware(false)
                        .build(),
                )
            }.getOrNull() as? SuccessResult ?: continue

            val rgb = withContext(Dispatchers.Default) {
                runCatching {
                    val bitmap = result.image.toBitmap(width = 32, height = 32)
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    ArtworkPalette.ambientArgb(pixels)
                }.getOrNull()
            }
            synchronized(known) { known[url] = rgb }
            return rgb?.toComposeColor()
        }
        return null
    }

    private fun ArtworkPalette.RGB.toComposeColor(): Color = Color(red.toFloat(), green.toFloat(), blue.toFloat())
}

/** Keeps the previous ambient hue while the next artwork loads so carousel changes crossfade cleanly. */
@Composable
fun rememberAmbientColor(urls: List<String?>): Color? {
    val context = LocalContext.current
    var target by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(urls) {
        val next = AmbientColorCache.colorFor(context, urls)
        if (next != null) target = next
    }
    val animated by animateColorAsState(
        targetValue = target ?: Color.Transparent,
        animationSpec = tween(durationMillis = 500, easing = CinemaEaseOut),
        label = "ambientColor",
    )
    return if (target == null && animated == Color.Transparent) null else animated
}

/** Full-width ambient wash drawn behind the top of a scrolling hero page, fading cleanly into the canvas. */
@Composable
fun AmbientWash(color: Color?, heroHeight: Dp, modifier: Modifier = Modifier) {
    val palette = AntennaPalette.colors
    val tint = color?.copy(alpha = if (palette.isDark) 0.56f else 0.16f) ?: Color.Transparent
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(heroHeight).background(tint))
        Box(
            Modifier.fillMaxWidth().height(520.dp).background(
                Brush.verticalGradient(
                    0.0f to tint,
                    0.45f to tint.copy(alpha = tint.alpha * 0.42f),
                    1.0f to Color.Transparent,
                ),
            ),
        )
    }
}

/** Positions [AmbientWash] behind a scrolling `LazyColumn` so it adds zero layout height below the hero. */
@Composable
fun ScrollingAmbientBackdrop(color: Color?, heroHeight: Dp, listState: LazyListState, itemSpacing: Dp = 0.dp) {
    val density = LocalDensity.current
    val heroPx = with(density) { heroHeight.toPx() }
    val spacingPx = with(density) { itemSpacing.toPx() }
    val tailPx = with(density) { 520.dp.toPx() }
    val maxScroll = heroPx + spacingPx + tailPx
    val offsetY by remember(listState, heroPx, spacingPx, tailPx) {
        derivedStateOf {
            when (listState.firstVisibleItemIndex) {
                0 -> -listState.firstVisibleItemScrollOffset.toFloat()
                1 -> -(heroPx + spacingPx + listState.firstVisibleItemScrollOffset.toFloat())
                else -> -maxScroll
            }
        }
    }
    if (offsetY > -maxScroll) {
        AmbientWash(color, heroHeight, Modifier.graphicsLayer { translationY = offsetY })
    }
}

/**
 * Top protection for status-bar icons plus a rich bottom fade melting hero artwork seamlessly into the
 * ambient-tinted canvas.
 */
@Composable
fun HeroScrim(color: Color?, modifier: Modifier = Modifier) {
    val palette = AntennaPalette.colors
    val base = palette.canvas
    val tinted = color?.let {
        if (palette.isDark) {
            Color(
                red = base.red + (it.red - base.red) * 0.56f,
                green = base.green + (it.green - base.green) * 0.56f,
                blue = base.blue + (it.blue - base.blue) * 0.56f,
                alpha = 1f,
            )
        } else {
            base
        }
    } ?: base
    Box(modifier.fillMaxSize()) {
        // Top scrim so status-bar icons stay legible on bright artwork.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.45f),
                    0.26f to Color.Transparent,
                ),
            ),
        )
        // Bottom melt into the page's ambient tone.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.28f to Color.Transparent,
                    0.58f to if (palette.isDark) tinted.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.35f),
                    0.82f to if (palette.isDark) tinted.copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.80f),
                    1.0f to if (palette.isDark) tinted else Color.Black.copy(alpha = 0.94f),
                ),
            ),
        )
    }
}
