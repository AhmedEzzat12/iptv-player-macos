// Values from docs/design-system/tokens.json ("type"). MarqueeTokensTest checks every one against the file.
package app.tuner.tv.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Marquee's nine type styles, in the system font (Roboto or Google Sans, which the design system allows): Inter as a
 * downloadable font needs Play services and a network the first time the app opens.
 */
object MarqueeTypography {
    val hero = style(44, 48, FontWeight.Bold, (-0.5).sp)
    val title1 = style(34, 40, FontWeight.Bold, (-0.3).sp)
    val title2 = style(28, 34, FontWeight.SemiBold)
    val title3 = style(22, 28, FontWeight.SemiBold)
    val headline = style(18, 24, FontWeight.SemiBold)
    val body = style(16, 24, FontWeight.Normal)
    val callout = style(15, 22, FontWeight.Medium)
    val caption = style(13, 18, FontWeight.Medium)
    /** Always set in capitals. */
    val overline = style(12, 16, FontWeight.Bold, 0.08.em)
    /** Badge text: `overline` with the tracking components/Badge/README.md gives (+0.04em). */
    val badge = overline.copy(letterSpacing = 0.04.em)

    private fun style(size: Int, line: Int, weight: FontWeight, tracking: TextUnit = 0.sp) =
        TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = tracking)
}
