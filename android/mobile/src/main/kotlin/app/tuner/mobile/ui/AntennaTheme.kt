package app.tuner.mobile.ui

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Plain Material 3 with Material You (phone design → Decisions): the wallpaper's dynamic colours on Android 12+, the
 * system's light/dark setting, and Antenna's own scheme where dynamic colour doesn't exist.
 */
@Composable
fun AntennaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val scheme = antennaColorScheme(LocalContext.current, darkTheme, dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    MaterialTheme(colorScheme = scheme, content = content)
}

/** The Apple apps' default accent, ynotv's "dark-cyan" (requirements APP-4). */
private val AntennaCyan = Color(0xFF00D4FF)

/** Antenna's fallback schemes: cyan primary on near-black, as the Apple apps look by default. */
private val AntennaDark = darkColorScheme(
    primary = AntennaCyan,
    onPrimary = Color(0xFF00363F),
    primaryContainer = Color(0xFF004E5B),
    onPrimaryContainer = Color(0xFFA2EEFF),
    background = Color(0xFF0B0B0F),
    surface = Color(0xFF0B0B0F),
)
private val AntennaLight = lightColorScheme(
    primary = Color(0xFF00687A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA9EDFF),
    onPrimaryContainer = Color(0xFF001F26),
)

/**
 * Which colour scheme the app draws with.
 *
 * Policy today: dynamic colour wherever the device has it, Antenna's cyan scheme otherwise.
 * TODO(owner): decide the long-term policy. See the open question in the phone design.
 */
internal fun antennaColorScheme(context: Context, dark: Boolean, dynamicAvailable: Boolean): ColorScheme = when {
    dynamicAvailable && dark -> dynamicDarkColorScheme(context)
    dynamicAvailable -> dynamicLightColorScheme(context)
    dark -> AntennaDark
    else -> AntennaLight
}
