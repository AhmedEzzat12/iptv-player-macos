// Port of Sources/TunerCore/Metadata/ArtworkPalette.swift
package app.tuner.core.metadata

import kotlin.math.pow

/**
 * Picks the colour a page takes from its artwork (Home's hero, movie and show pages, channel cards).
 */
public object ArtworkPalette {
    public data class RGB(val red: Double, val green: Double, val blue: Double) {
        /** WCAG relative luminance. */
        public val luminance: Double
            get() {
                fun linear(c: Double): Double = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
                return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
            }
    }

    /**
     * The picture's strongest colour, darkened enough for white text on top (luminance <= 0.12, about 6:1).
     * `rgba` is 8-bit premultiplied pixels of a small copy. Null for greyscale pictures, which have no colour to take.
     *
     * Pixels vote for their hue, weighted by how colourful they are: a plain average would turn a blue night with a
     * yellow moon into grey.
     */
    public fun ambientRgba(rgba: ByteArray): RGB? {
        val bins = 24
        val votes = DoubleArray(bins)
        val sumR = DoubleArray(bins)
        val sumG = DoubleArray(bins)
        val sumB = DoubleArray(bins)
        var visible = 0.0
        var i = 0
        while (i < rgba.size - 3) {
            val a = rgba[i + 3].toInt() and 0xFF
            if (a > 127) {
                visible += 1.0
                val r = (rgba[i].toInt() and 0xFF) / 255.0
                val g = (rgba[i + 1].toInt() and 0xFF) / 255.0
                val b = (rgba[i + 2].toInt() and 0xFF) / 255.0
                accumulate(r, g, b, bins, votes, sumR, sumG, sumB)
            }
            i += 4
        }
        return finish(visible, bins, votes, sumR, sumG, sumB)
    }

    /**
     * Same hue-voting logic directly over Android packed ARGB integers (`Bitmap.getPixels`).
     */
    public fun ambientArgb(argb: IntArray): RGB? {
        val bins = 24
        val votes = DoubleArray(bins)
        val sumR = DoubleArray(bins)
        val sumG = DoubleArray(bins)
        val sumB = DoubleArray(bins)
        var visible = 0.0
        for (pixel in argb) {
            val a = (pixel ushr 24) and 0xFF
            if (a > 127) {
                visible += 1.0
                val r = ((pixel ushr 16) and 0xFF) / 255.0
                val g = ((pixel ushr 8) and 0xFF) / 255.0
                val b = (pixel and 0xFF) / 255.0
                accumulate(r, g, b, bins, votes, sumR, sumG, sumB)
            }
        }
        return finish(visible, bins, votes, sumR, sumG, sumB)
    }

    private fun accumulate(
        r: Double,
        g: Double,
        b: Double,
        bins: Int,
        votes: DoubleArray,
        sumR: DoubleArray,
        sumG: DoubleArray,
        sumB: DoubleArray,
    ) {
        val high = maxOf(r, g, b)
        val low = minOf(r, g, b)
        val chroma = high - low
        if (chroma <= 0.06) return
        val sector = when (high) {
            r -> (g - b) / chroma
            g -> (b - r) / chroma + 2.0
            else -> (r - g) / chroma + 4.0
        }
        val wrapped = if (sector < 0.0) sector + 6.0 else sector
        val bin = minOf(bins - 1, (wrapped / 6.0 * bins).toInt())
        votes[bin] += chroma
        sumR[bin] += r * chroma
        sumG[bin] += g * chroma
        sumB[bin] += b * chroma
    }

    private fun finish(
        visible: Double,
        bins: Int,
        votes: DoubleArray,
        sumR: DoubleArray,
        sumG: DoubleArray,
        sumB: DoubleArray,
    ): RGB? {
        if (visible <= 0.0) return null
        val smoothed = DoubleArray(bins) { idx ->
            votes[idx] + 0.5 * (votes[(idx + 1) % bins] + votes[(idx + bins - 1) % bins])
        }
        var best = -1
        var bestScore = -1.0
        for (idx in 0 until bins) {
            if (votes[idx] > 0.0 && smoothed[idx] > bestScore) {
                bestScore = smoothed[idx]
                best = idx
            }
        }
        if (best < 0 || smoothed[best] / visible <= 0.02) return null
        var color = RGB(
            red = sumR[best] / votes[best],
            green = sumG[best] / votes[best],
            blue = sumB[best] / votes[best],
        )
        while (color.luminance > 0.12) {
            color = RGB(color.red * 0.92, color.green * 0.92, color.blue * 0.92)
        }
        return color
    }
}
