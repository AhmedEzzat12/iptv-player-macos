// Values from docs/design-system/tokens.json ("color"). MarqueeTokensTest checks every one against the file.
package app.tuner.tv.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Marquee's colour tokens, one property per token (`surface-100` is `surface100`). What each is for: tokens.json. */
@Immutable
data class MarqueeColors(
    val isDark: Boolean,
    val bg: Color,
    val surface100: Color,
    val surface200: Color,
    val surface300: Color,
    val material: Color,
    val line: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkSubtle: Color,
    val focusSurface: Color,
    val onFocus: Color,
    val accent: Color,
    val onAccent: Color,
    val live: Color,
    val onLive: Color,
    // Artwork is always dark, so these are the same in both themes.
    val scrim: Color = Color(0xD10B0B0F),
    val onArt: Color = Color(0xFFF5F5F7),
    val focusOnArt: Color = Color(0xFFFFFFFF),
    val onFocusOnArt: Color = Color(0xFF0B0B0F),
    /** Placeholder artwork: previews only. */
    val artUmber: Color = Color(0xFF4A3022),
    val artTeal: Color = Color(0xFF1D4644),
    val artSlate: Color = Color(0xFF2C3850),
    val artOchre: Color = Color(0xFF7A5A1C),
)

val MarqueeDarkColors = MarqueeColors(
    isDark = true,
    bg = Color(0xFF0B0B0F),
    surface100 = Color(0xFF17171D),
    surface200 = Color(0xFF24242C),
    surface300 = Color(0xFF303039),
    material = Color(0xB81C1C22),
    line = Color(0x24FFFFFF),
    ink = Color(0xFFF5F5F7),
    inkMuted = Color(0xFFA8A8B3),
    inkSubtle = Color(0xFF8C8C97),
    focusSurface = Color(0xFFFFFFFF),
    onFocus = Color(0xFF0B0B0F),
    accent = Color(0xFF4CC2FF),
    onAccent = Color(0xFF0B0B0F),
    live = Color(0xFFFF5A4F),
    onLive = Color(0xFF0B0B0F),
)

/** Built and tested, but not offered: the app has no light-mode setting. */
val MarqueeLightColors = MarqueeColors(
    isDark = false,
    bg = Color(0xFFF2F2F5),
    surface100 = Color(0xFFFFFFFF),
    surface200 = Color(0xFFE4E4EA),
    surface300 = Color(0xFFD6D6DE),
    material = Color(0xB8FFFFFF),
    line = Color(0x24111114),
    ink = Color(0xFF111114),
    inkMuted = Color(0xFF4F4F58),
    inkSubtle = Color(0xFF62626C),
    focusSurface = Color(0xFF111114),
    onFocus = Color(0xFFFFFFFF),
    accent = Color(0xFF0068B8),
    onAccent = Color(0xFFFFFFFF),
    live = Color(0xFFC8261C),
    onLive = Color(0xFFFFFFFF),
)
