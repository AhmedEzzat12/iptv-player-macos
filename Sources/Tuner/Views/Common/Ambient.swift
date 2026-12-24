import SwiftUI
import TunerCore

// Pages take their colour from the artwork on them: Home from the featured title, a movie or show page from its
// backdrop, a live card from the channel's logo. `ArtworkPalette` (TunerCore) picks the colour; this file loads the
// picture, remembers the answer and draws the wash.

@MainActor
enum AmbientColor {
    private static var known: [String: ArtworkPalette.RGB?] = [:]

    /// The colour of the first of `urls` that loads; nil when none does or the picture has no colour.
    static func color(for urls: [String?]) async -> Color? {
        for raw in urls {
            guard let raw = raw?.nilIfEmpty, let url = URL(string: raw), url.scheme != nil else { continue }
            if let answer = known[raw] { return answer.map(Color.init) }
            guard let image = await ArtworkLoader.shared.image(for: url, maxPixels: 128) else { continue }
            let answer = await Task.detached(priority: .utility) { ArtworkPalette.ambient(rgba: pixels(of: image)) }.value
            if known.count > 500 { known.removeAll() }
            known[raw] = .some(answer)
            return answer.map(Color.init)
        }
        return nil
    }

    /// A 32×32 RGBA copy.
    nonisolated private static func pixels(of image: CGImage) -> [UInt8] {
        let side = 32
        var data = [UInt8](repeating: 0, count: side * side * 4)
        data.withUnsafeMutableBytes { buffer in
            let context = CGContext(data: buffer.baseAddress, width: side, height: side, bitsPerComponent: 8, bytesPerRow: side * 4,
                                    space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)
            context?.interpolationQuality = .medium
            context?.draw(image, in: CGRect(x: 0, y: 0, width: side, height: side))
        }
        return data
    }
}

private extension Color {
    init(_ rgb: ArtworkPalette.RGB) { self.init(red: rgb.red, green: rgb.green, blue: rgb.blue) }
}

extension View {
    /// Keeps `color` on the artwork's colour, crossfading when it changes. The old colour stays until the new one is known.
    func ambientColor(_ color: Binding<Color?>, from urls: [String?]) -> some View {
        task(id: urls) {
            let new = await AmbientColor.color(for: urls)
            guard !Task.isCancelled, new != color.wrappedValue else { return }
            withAnimation(.easeInOut(duration: 0.8)) { color.wrappedValue = new }
        }
    }
}

/// The page background tinted by an ambient colour (a wash in light mode, a deep tone in dark mode).
struct AmbientFill: View {
    @Environment(\.colorScheme) private var scheme
    let color: Color?

    var body: some View {
        ZStack {
            VODTheme.background
            if let color { color.opacity(scheme == .dark ? 0.62 : 0.16) }
        }
    }
}

/// Behind a page's scrolling content: the tint at full strength under the hero, then fading into the plain background.
struct AmbientWash: View {
    let color: Color?
    let heroHeight: CGFloat

    var body: some View {
        VStack(spacing: 0) {
            AmbientFill(color: color).frame(height: heroHeight)
            AmbientFill(color: color)
                .mask { LinearGradient(colors: [.black, .black.opacity(0.45), .clear], startPoint: .top, endPoint: .bottom) }
                .frame(height: 620)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// Between a hero's artwork and its text: the picture melts into the page's tint. In light mode the text still needs a
/// dark picture under it, so the scrim is black and only the last few points blend into the page.
struct HeroScrim: View {
    let color: Color?
    /// The page's own scheme (heroes force dark mode inside themselves).
    let pageScheme: ColorScheme

    var body: some View {
        ZStack(alignment: .bottom) {
            LinearGradient(stops: [.init(color: .black.opacity(0.4), location: 0), .init(color: .clear, location: 0.25)],
                           startPoint: .top, endPoint: .bottom)
            if pageScheme == .dark {
                AmbientFill(color: color)
                    .mask {
                        LinearGradient(stops: [.init(color: .clear, location: 0.3), .init(color: .black.opacity(0.55), location: 0.6),
                                               .init(color: .black.opacity(0.9), location: 0.82), .init(color: .black, location: 1)],
                                       startPoint: .top, endPoint: .bottom)
                    }
            } else {
                LinearGradient(stops: [.init(color: .clear, location: 0.25), .init(color: .black.opacity(0.3), location: 0.55),
                                       .init(color: .black.opacity(0.92), location: 1)], startPoint: .top, endPoint: .bottom)
                AmbientFill(color: color)
                    .environment(\.colorScheme, pageScheme)
                    .mask { LinearGradient(colors: [.clear, .black], startPoint: .top, endPoint: .bottom) }
                    .frame(height: 28)
            }
        }
        .allowsHitTesting(false)
    }
}

extension Font {
    /// The app's display face, for titles only: the system font, heavy and wide.
    static func tunerDisplay(_ size: CGFloat, weight: Font.Weight = .heavy) -> Font {
        .system(size: size, weight: weight).width(.expanded)
    }
}
