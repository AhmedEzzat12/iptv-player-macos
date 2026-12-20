package app.tuner.tv.designsystem

import android.animation.ValueAnimator
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.LocalTextStyle

private val LocalColors = staticCompositionLocalOf { MarqueeDarkColors }
private val LocalElevation = staticCompositionLocalOf { MarqueeDarkElevation }
private val LocalMotion = staticCompositionLocalOf { MarqueeMotion(reduced = false) }

/** Whether controls here sit on artwork (`.mq-on-art`): they keep the dark-theme look in both themes. */
internal val LocalOnArt = staticCompositionLocalOf { false }

/** The Marquee TV theme's values; the guidelines are in docs/design-system/README.md. */
object MarqueeTheme {
    val colors: MarqueeColors @Composable @ReadOnlyComposable get() = LocalColors.current
    val elevation: MarqueeElevation @Composable @ReadOnlyComposable get() = LocalElevation.current
    val motion: MarqueeMotion @Composable @ReadOnlyComposable get() = LocalMotion.current
    val type get() = MarqueeTypography
}

/** Dark by default, always: the light scheme is ready for when the app has a setting for it. */
@Composable
fun MarqueeTheme(dark: Boolean = true, reduceMotion: Boolean = systemReducesMotion(), content: @Composable () -> Unit) {
    val colors = if (dark) MarqueeDarkColors else MarqueeLightColors
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalElevation provides if (dark) MarqueeDarkElevation else MarqueeLightElevation,
        LocalMotion provides remember(reduceMotion) { MarqueeMotion(reduceMotion) },
        // TV Material's Text and Icon read these; outside a Surface they would default to black.
        LocalContentColor provides colors.ink,
        LocalTextStyle provides MarqueeTypography.body,
        content = content,
    )
}

/** Content on artwork: `on-art` text, and controls that look the same in both themes. */
@Composable
fun MarqueeOnArt(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOnArt provides true, LocalContentColor provides MarqueeTheme.colors.onArt, content = content)
}

/** "Remove animations" (or an animator duration scale of 0) in the TV's accessibility settings, followed live. */
@Composable
private fun systemReducesMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var reduced by remember { mutableStateOf(!ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(resolver) {
        fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduced = read() }
        }
        reduced = read()
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}
