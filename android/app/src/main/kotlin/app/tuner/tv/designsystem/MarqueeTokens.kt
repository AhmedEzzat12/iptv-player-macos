// Values from docs/design-system/tokens.json ("spacing", "radius", "shadow", "scale", "opacity"); MarqueeTokensTest
// checks them against the file. MarqueeMotion and MarqueeSizes aren't in tokens.json: they come from the design
// system's READMEs and components/bundle.css, or are marked as this app's own.
package app.tuner.tv.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object MarqueeDimens {
    val space1 = 4.dp
    val space2 = 8.dp
    val space3 = 12.dp
    val space4 = 16.dp
    val space5 = 20.dp
    val space6 = 24.dp
    val space8 = 32.dp
    val space12 = 48.dp
    /** Overscan-safe insets: nothing readable outside them. */
    val safeX = 48.dp
    val safeY = 27.dp
}

object MarqueeShapes {
    val radiusSm = 6.dp
    val radiusMd = 12.dp
    val radiusLg = 16.dp
    val radiusXl = 24.dp

    val sm = RoundedCornerShape(radiusSm)
    val md = RoundedCornerShape(radiusMd)
    val lg = RoundedCornerShape(radiusLg)
    val xl = RoundedCornerShape(radiusXl)
    val pill = CircleShape
}

@Immutable
data class MarqueeShadow(val offsetY: Dp, val blur: Dp, val color: Color)

@Immutable
data class MarqueeElevation(val rest: MarqueeShadow, val focus: MarqueeShadow)

val MarqueeDarkElevation = MarqueeElevation(
    rest = MarqueeShadow(4.dp, 12.dp, Color(0x59000000)),
    focus = MarqueeShadow(24.dp, 48.dp, Color(0x99000000)),
)
val MarqueeLightElevation = MarqueeElevation(
    rest = MarqueeShadow(2.dp, 8.dp, Color(0x1F111114)),
    focus = MarqueeShadow(20.dp, 40.dp, Color(0x47111114)),
)

object MarqueeScale {
    const val FOCUS = 1.08f
    const val CONTROL = 1.05f
    const val PRESS = 0.96f
    /** List rows (README, "The focus engine"); tokens.json has no token for it. */
    const val ROW = 1.02f
}

object MarqueeOpacity {
    const val DISABLED = 0.38f
    const val CAPTION_REST = 0f
    /** Secondary text on artwork, and a focused row's value and icon (bundle.css). */
    const val ON_ART_MUTED = 0.85f
    const val ON_FOCUS_MUTED = 0.7f
}

/** Durations and easing (README, "The focus engine"; bundle.css). With Reduce Motion on, every change is instant. */
@Immutable
class MarqueeMotion(val reduced: Boolean) {
    fun <T> focus(): AnimationSpec<T> = if (reduced) snap() else tween(FOCUS_MS, easing = FocusEasing)
    fun <T> press(): AnimationSpec<T> = if (reduced) snap() else tween(PRESS_MS)

    companion object {
        const val FOCUS_MS = 220
        const val PRESS_MS = 90
        /** How long each hero title stays (components/Hero/README.md). */
        const val HERO_ADVANCE_MS = 8000L
        /** This app's own: one hero title dissolving into the next. */
        const val HERO_FADE_MS = 700
        val FocusEasing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)
    }
}

object MarqueeSizes {
    // components/PosterCard, LandscapeCard
    val posterWidth = 132.dp
    val posterHeight = 198.dp
    val landscapeWidth = 248.dp
    val landscapeHeight = 140.dp
    /** How far a focused card's caption sits below the art, making room for the lift. */
    val captionNudge = 8.dp

    // components/Button, Tabs
    val button = 48.dp
    val buttonPadding = 28.dp
    val icon = 24.dp
    val tab = 40.dp
    val tabPadding = 20.dp
    val tabBarPadding = 6.dp
    val tabBar = tab + tabBarPadding * 2

    // components/ListRow
    val row = 56.dp
    val listWidth = 480.dp
    val rowIcon = 20.dp
    val switchWidth = 44.dp
    val switchHeight = 26.dp
    val switchKnob = 20.dp
    val switchInset = 3.dp

    // components/Badge, Progress, Hero
    val badge = 22.dp
    val badgeDot = 6.dp
    val hairline = 1.dp
    /** Backdrop blur radius for Liquid Glass floating chrome (tokens.json `material` blur). */
    val glassBlur = 24.dp
    val progress = 4.dp
    val hero = 432.dp
    val heroTextWidth = 440.dp
    val heroTextBottom = 40.dp
    val heroDot = 6.dp
    val heroDotCurrent = 20.dp

    // This app's own, for what Marquee has no component for (docs/design-system/AUDIT.md, D3 and D4).
    /** Category lists: providers have dozens, and 56 dp rows would show seven. */
    val rowDense = 40.dp
    val rowWithDetail = 68.dp
    val sideList = 240.dp
    val channelRow = 80.dp
    val channelLogoWidth = 96.dp
    val channelLogoHeight = 56.dp
    val inlineProgress = 64.dp
    val guideRow = 60.dp
    val guideChannel = 200.dp
    val guideRuler = 30.dp
    val guideLogoWidth = 40.dp
    val guideLogoHeight = 28.dp
    val guideNow = 2.dp
    val titleArt = 96.dp
    val titleArtWidth = 400.dp
    val detailTextWidth = 600.dp
    val resumeBar = 120.dp
    val creditRole = 96.dp
    val field = 56.dp
    val fieldWidth = 720.dp
    /** Room below a form so a field can scroll clear of the TV on-screen keyboard. */
    val keyboardRoom = 240.dp
    val keyboardPeek = 220.dp
    val qrCode = 320.dp
    val playerSymbol = 96.dp
    val playerIcon = 56.dp
    val playerSpinner = 64.dp
    val playerStroke = 6.dp
    val playerLogoWidth = 72.dp
    val playerLogoHeight = 44.dp
    val scrubber = 6.dp
    val scrubberThumb = 14.dp
    val playerPanel = 400.dp
    val upNextArtWidth = 160.dp
    val upNextArtHeight = 90.dp
    val upNextText = 260.dp
    /** Where a card over the video sits while the controls are showing: clear of them. */
    val abovePlayerControls = 152.dp
}
