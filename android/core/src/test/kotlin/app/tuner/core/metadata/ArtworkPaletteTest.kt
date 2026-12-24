package app.tuner.core.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ArtworkPaletteTest {
    private fun solidRgba(r: Int, g: Int, b: Int, a: Int = 255, count: Int = 16): ByteArray {
        val out = ByteArray(count * 4)
        for (i in 0 until count) {
            out[i * 4] = r.toByte()
            out[i * 4 + 1] = g.toByte()
            out[i * 4 + 2] = b.toByte()
            out[i * 4 + 3] = a.toByte()
        }
        return out
    }

    private fun packArgb(r: Int, g: Int, b: Int, a: Int = 255): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    @Test
    fun saturatedColorsKeepHueAndClampLuminance() {
        val red = ArtworkPalette.ambientRgba(solidRgba(255, 20, 20))
        assertNotNull(red)
        assertTrue(red!!.red > red.green && red.red > red.blue)
        assertTrue(red.luminance <= 0.12)

        val blue = ArtworkPalette.ambientRgba(solidRgba(20, 80, 255))
        assertNotNull(blue)
        assertTrue(blue!!.blue > blue.red && blue.blue > blue.green)
        assertTrue(blue.luminance <= 0.12)

        val cyan = ArtworkPalette.ambientRgba(solidRgba(0, 212, 255))
        assertNotNull(cyan)
        assertTrue(cyan!!.blue > cyan.red && cyan.green > cyan.red)
        assertTrue(cyan.luminance <= 0.12)
    }

    @Test
    fun greyscaleAndTransparentReturnNull() {
        assertNull(ArtworkPalette.ambientRgba(solidRgba(0, 0, 0)))
        assertNull(ArtworkPalette.ambientRgba(solidRgba(128, 128, 128)))
        assertNull(ArtworkPalette.ambientRgba(solidRgba(255, 255, 255)))
        assertNull(ArtworkPalette.ambientRgba(solidRgba(255, 0, 0, a = 100)))
        assertNull(ArtworkPalette.ambientRgba(ByteArray(0)))
        assertNull(ArtworkPalette.ambientArgb(IntArray(0)))
    }

    @Test
    fun colorfulAccentOverDarkGreyscaleWins() {
        val pixels = IntArray(100) { idx ->
            if (idx < 25) packArgb(255, 160, 0) else packArgb(20, 20, 20)
        }
        val color = ArtworkPalette.ambientArgb(pixels)
        assertNotNull(color)
        assertTrue(color!!.red > color.green && color.green > color.blue)
        assertTrue(color.luminance <= 0.12)
    }

    @Test
    fun argbMatchesRgba() {
        val samples = listOf(
            intArrayOf(12, 22, 30, 255),
            intArrayOf(0, 180, 220, 255),
            intArrayOf(0, 200, 240, 255),
            intArrayOf(200, 50, 80, 64),
            intArrayOf(10, 10, 10, 255),
        )
        val rgba = ByteArray(samples.size * 4)
        val argb = IntArray(samples.size)
        for (i in samples.indices) {
            val s = samples[i]
            rgba[i * 4] = s[0].toByte()
            rgba[i * 4 + 1] = s[1].toByte()
            rgba[i * 4 + 2] = s[2].toByte()
            rgba[i * 4 + 3] = s[3].toByte()
            argb[i] = packArgb(s[0], s[1], s[2], s[3])
        }
        assertEquals(ArtworkPalette.ambientRgba(rgba), ArtworkPalette.ambientArgb(argb))
    }
}
