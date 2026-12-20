package app.tuner.tv.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The Kotlin theme says exactly what docs/design-system/tokens.json says: same tokens, same values, none missing. */
class MarqueeTokensTest {
    private val json = Json.parseToJsonElement(File("../../docs/design-system/tokens.json").readText()).jsonObject

    private fun tokens(group: String): Map<String, JsonObject> =
        json.getValue(group).jsonObject.getValue("tokens").jsonArray.map { it.jsonObject }.associateBy { it.text("name") }
    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
    private fun JsonObject.value(theme: String) = getValue("value").jsonObject.text(theme)
    private fun px(value: String): Dp = value.removeSuffix("px").toFloat().dp
    private fun size(value: String): TextUnit = if (value.endsWith("em")) value.removeSuffix("em").toFloat().em else value.removeSuffix("px").toFloat().sp

    /** `#rrggbb` or `rgba(r,g,b,a)` as ARGB. */
    private fun argb(css: String): Int = if (css.startsWith("#")) (0xFF000000 or css.drop(1).toLong(16)).toInt() else {
        val (r, g, b, a) = css.substringAfter("rgba(").substringBefore(")").split(",").map { it.trim().toFloat() }
        ((a * 255).roundToInt() shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
    }
    private fun hex(argb: Int) = "%08X".format(argb)

    private fun colors(c: MarqueeColors): Map<String, Color> = mapOf(
        "bg" to c.bg, "surface-100" to c.surface100, "surface-200" to c.surface200, "surface-300" to c.surface300,
        "material" to c.material, "line" to c.line, "ink" to c.ink, "ink-muted" to c.inkMuted, "ink-subtle" to c.inkSubtle,
        "focus-surface" to c.focusSurface, "on-focus" to c.onFocus, "accent" to c.accent, "on-accent" to c.onAccent,
        "live" to c.live, "on-live" to c.onLive, "scrim" to c.scrim, "on-art" to c.onArt, "focus-on-art" to c.focusOnArt,
        "on-focus-on-art" to c.onFocusOnArt, "art-umber" to c.artUmber, "art-teal" to c.artTeal, "art-slate" to c.artSlate,
        "art-ochre" to c.artOchre,
    )

    @Test fun colorsMatch() {
        for ((theme, scheme) in listOf("dark" to MarqueeDarkColors, "light" to MarqueeLightColors)) {
            val expected = tokens("color").mapValues { hex(argb(it.value.value(theme))) }
            assertEquals(expected, colors(scheme).mapValues { hex(it.value.toArgb()) }, theme)
        }
    }

    @Test fun typographyMatches() {
        val t = MarqueeTypography
        val actual = mapOf("hero" to t.hero, "title-1" to t.title1, "title-2" to t.title2, "title-3" to t.title3, "headline" to t.headline,
            "body" to t.body, "callout" to t.callout, "caption" to t.caption, "overline" to t.overline)
        val styles = json.getValue("type").jsonObject.getValue("groups").jsonArray
            .flatMap { it.jsonObject.getValue("styles").jsonArray }.map { it.jsonObject }.associateBy { it.text("name") }
        assertEquals(styles.keys, actual.keys)
        for ((name, s) in styles) {
            val style: TextStyle = actual.getValue(name)
            assertEquals(size(s.text("fontSize")), style.fontSize, "$name size")
            assertEquals(size(s.text("lineHeight")), style.lineHeight, "$name line")
            assertEquals(s.text("fontWeight").toInt(), style.fontWeight?.weight, "$name weight")
            assertEquals(s["letterSpacing"]?.jsonPrimitive?.content?.let(::size) ?: 0.sp, style.letterSpacing, "$name tracking")
        }
    }

    @Test fun spacingMatches() {
        val d = MarqueeDimens
        assertEquals(tokens("spacing").mapValues { px(it.value.text("value")) }, mapOf("space-1" to d.space1, "space-2" to d.space2,
            "space-3" to d.space3, "space-4" to d.space4, "space-5" to d.space5, "space-6" to d.space6, "space-8" to d.space8,
            "space-12" to d.space12, "safe-x" to d.safeX, "safe-y" to d.safeY))
    }

    @Test fun radiusMatches() {
        val s = MarqueeShapes
        // radius-pill (999) is a circle shape: fully round whatever the size.
        assertEquals(tokens("radius").mapValues { px(it.value.text("value")) } - "radius-pill",
            mapOf("radius-sm" to s.radiusSm, "radius-md" to s.radiusMd, "radius-lg" to s.radiusLg, "radius-xl" to s.radiusXl))
        assertEquals("999px", tokens("radius").getValue("radius-pill").text("value"))
    }

    @Test fun shadowsMatch() {
        fun css(s: MarqueeShadow) = Triple(s.offsetY, s.blur, hex(s.color.toArgb()))
        fun parse(v: String) = v.split(" ", limit = 4).let { Triple(px(it[1]), px(it[2]), hex(argb(it[3]))) }
        for ((theme, e) in listOf("dark" to MarqueeDarkElevation, "light" to MarqueeLightElevation)) {
            assertEquals(tokens("shadow").mapValues { parse(it.value.value(theme)) }, mapOf("shadow-rest" to css(e.rest), "shadow-focus" to css(e.focus)), theme)
        }
    }

    @Test fun scalesAndOpacitiesMatch() {
        assertEquals(tokens("scale").mapValues { it.value.text("value").toFloat() },
            mapOf("scale-focus" to MarqueeScale.FOCUS, "scale-control" to MarqueeScale.CONTROL, "scale-press" to MarqueeScale.PRESS))
        assertEquals(tokens("opacity").mapValues { it.value.text("value").toFloat() },
            mapOf("opacity-disabled" to MarqueeOpacity.DISABLED, "opacity-caption-rest" to MarqueeOpacity.CAPTION_REST))
    }
}
