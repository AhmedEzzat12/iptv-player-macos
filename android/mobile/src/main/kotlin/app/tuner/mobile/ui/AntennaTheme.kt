package app.tuner.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The Apple apps' seven accent colours (requirements APP-4). Default is Cyan. */
enum class AntennaAccent(val raw: String, val label: String, val darkColor: Color, val lightColor: Color) {
    CYAN("cyan", "Cyan", Color(0xFF00D4FF), Color(0xFF007A94)),
    BLUE("blue", "Blue", Color(0xFF3B9EFF), Color(0xFF0066CC)),
    PURPLE("purple", "Purple", Color(0xFFA855F7), Color(0xFF7E22CE)),
    CRIMSON("crimson", "Crimson", Color(0xFFF43F5E), Color(0xFFBE123C)),
    ORANGE("orange", "Orange", Color(0xFFFF8A2B), Color(0xFFC2510A)),
    GREEN("green", "Green", Color(0xFF22C55E), Color(0xFF15803D)),
    GOLD("gold", "Gold", Color(0xFFF5B942), Color(0xFFA16207));

    companion object {
        fun of(raw: String): AntennaAccent = entries.firstOrNull { it.raw == raw } ?: CYAN
    }
}

/**
 * Antenna's cinema palette: deep obsidian canvas, crisp tonal elevation, hairline dividers, and zero fake glass sheen.
 * Artwork supplies the colour through [rememberAmbientColor]; accent is reserved for active states and live progress.
 */
@Immutable
data class AntennaColors(
    val canvas: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val navBar: Color,
    val floatingButton: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val live: Color,
    val warning: Color,
    val isDark: Boolean,
)

private fun cinemaDarkColors(accent: AntennaAccent) = AntennaColors(
    canvas = Color(0xFF09090D),
    surface1 = Color(0xFF13131A),
    surface2 = Color(0xFF1C1C26),
    surface3 = Color(0xFF272734),
    navBar = Color(0xEB12121A),
    floatingButton = Color(0xB312121A),
    hairline = Color(0x1CFFFFFF),
    inkPrimary = Color(0xFFF6F6FA),
    inkSecondary = Color(0xFFA6A6B5),
    inkTertiary = Color(0xFF707082),
    accent = accent.darkColor,
    onAccent = Color(0xFF041318),
    live = Color(0xFFFF3B30),
    warning = Color(0xFFF5B942),
    isDark = true,
)

private fun cinemaLightColors(accent: AntennaAccent) = AntennaColors(
    canvas = Color(0xFFF4F5F8),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE9EBF0),
    surface3 = Color(0xFFDDE0E8),
    navBar = Color(0xEEFFFFFF),
    floatingButton = Color(0xA612121A),
    hairline = Color(0x1A0B0B10),
    inkPrimary = Color(0xFF0D0D12),
    inkSecondary = Color(0xFF555566),
    inkTertiary = Color(0xFF7E7E90),
    accent = accent.lightColor,
    onAccent = Color.White,
    live = Color(0xFFD92D20),
    warning = Color(0xFFB45309),
    isDark = false,
)

val LocalAntennaColors = staticCompositionLocalOf { cinemaDarkColors(AntennaAccent.CYAN) }

object AntennaPalette {
    val colors: AntennaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAntennaColors.current
}

/** Cinematic grotesque type scale: bold, tightly tracked titles with clean, readable metadata weights. */
private val AntennaTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
)

@Composable
fun AntennaTheme(
    darkTheme: Boolean = true,
    accent: AntennaAccent = AntennaAccent.CYAN,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) cinemaDarkColors(accent) else cinemaLightColors(accent)
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.surface2,
            onPrimaryContainer = palette.inkPrimary,
            secondary = palette.inkPrimary,
            onSecondary = palette.canvas,
            secondaryContainer = palette.surface2,
            onSecondaryContainer = palette.inkPrimary,
            background = palette.canvas,
            onBackground = palette.inkPrimary,
            surface = palette.surface1,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.inkSecondary,
            surfaceContainerLowest = palette.canvas,
            surfaceContainerLow = palette.surface1,
            surfaceContainer = palette.surface1,
            surfaceContainerHigh = palette.surface2,
            surfaceContainerHighest = palette.surface3,
            outline = palette.hairline,
            outlineVariant = palette.hairline,
            error = Color(0xFFFF5A52),
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.surface2,
            onPrimaryContainer = palette.inkPrimary,
            secondary = palette.inkPrimary,
            onSecondary = palette.canvas,
            secondaryContainer = palette.surface2,
            onSecondaryContainer = palette.inkPrimary,
            background = palette.canvas,
            onBackground = palette.inkPrimary,
            surface = palette.surface1,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.inkSecondary,
            surfaceContainerLowest = palette.canvas,
            surfaceContainerLow = palette.surface1,
            surfaceContainer = palette.surface1,
            surfaceContainerHigh = palette.surface2,
            surfaceContainerHighest = palette.surface3,
            outline = palette.hairline,
            outlineVariant = palette.hairline,
            error = Color(0xFFD92D20),
            onError = Color.White,
        )
    }
    CompositionLocalProvider(LocalAntennaColors provides palette) {
        MaterialTheme(colorScheme = scheme, typography = AntennaTypography, content = content)
    }
}
