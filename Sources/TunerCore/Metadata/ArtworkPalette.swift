import Foundation

/// Picks the colour a page takes from its artwork (Home's hero, movie and show pages, channel cards).
public enum ArtworkPalette {
    public struct RGB: Equatable, Hashable, Sendable {
        public var red, green, blue: Double
        public init(red: Double, green: Double, blue: Double) {
            self.red = red
            self.green = green
            self.blue = blue
        }

        /// WCAG relative luminance.
        public var luminance: Double {
            func linear(_ c: Double) -> Double { c <= 0.04045 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4) }
            return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
        }
    }

    /// The picture's strongest colour, darkened enough for white text on top (luminance ≤ 0.12, about 6:1). `rgba` is
    /// 8-bit premultiplied pixels of a small copy. Nil for greyscale pictures, which have no colour to take.
    ///
    /// Pixels vote for their hue, weighted by how colourful they are: a plain average would turn a blue night with a
    /// yellow moon into grey.
    public static func ambient(rgba: [UInt8]) -> RGB? {
        let bins = 24
        var votes = [Double](repeating: 0, count: bins)
        var sums = [(r: Double, g: Double, b: Double)](repeating: (0, 0, 0), count: bins)
        var visible = 0.0
        for i in stride(from: 0, to: rgba.count - 3, by: 4) where rgba[i + 3] > 127 {
            visible += 1
            let r = Double(rgba[i]) / 255, g = Double(rgba[i + 1]) / 255, b = Double(rgba[i + 2]) / 255
            let high = max(r, g, b), chroma = high - min(r, g, b)
            guard chroma > 0.06 else { continue }
            let sector: Double = if high == r { (g - b) / chroma } else if high == g { (b - r) / chroma + 2 } else { (r - g) / chroma + 4 }
            let bin = min(bins - 1, Int((sector < 0 ? sector + 6 : sector) / 6 * Double(bins)))
            votes[bin] += chroma
            sums[bin].r += r * chroma
            sums[bin].g += g * chroma
            sums[bin].b += b * chroma
        }
        // Neighbouring hues count together, so a gradient isn't split across bins.
        let smoothed = votes.indices.map { votes[$0] + 0.5 * (votes[($0 + 1) % bins] + votes[($0 + bins - 1) % bins]) }
        guard visible > 0, let best = smoothed.indices.filter({ votes[$0] > 0 }).max(by: { smoothed[$0] < smoothed[$1] }),
              smoothed[best] / visible > 0.02 else { return nil }
        var color = RGB(red: sums[best].r / votes[best], green: sums[best].g / votes[best], blue: sums[best].b / votes[best])
        while color.luminance > 0.12 {
            color = RGB(red: color.red * 0.92, green: color.green * 0.92, blue: color.blue * 0.92)
        }
        return color
    }
}
