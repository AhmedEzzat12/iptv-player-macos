import SwiftUI
import TunerCore

/// Tilted columns of posters drifting past each other behind onboarding. They start as scenes drawn here (the app ships
/// no content, so no real titles) and turn into the user's own posters as their library arrives.
struct OnboardingArtworkWall: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let posters: [String]
    let tileWidth: CGFloat

    @ViewState private var start = Date()

    private static let tilesPerColumn = 5
    private static let gap: CGFloat = 14
    private static let period: TimeInterval = 70

    var body: some View {
        GeometryReader { geo in
            // Wide and tall enough that the tilt leaves no corner empty.
            let columns = Int((geo.size.width * 1.3 / (tileWidth + Self.gap)).rounded(.up))
            let distance = CGFloat(Self.tilesPerColumn) * (tileWidth * 1.5 + Self.gap)
            TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion)) { context in
                let progress = reduceMotion ? 0 : CGFloat(max(0, context.date.timeIntervalSince(start))
                    .truncatingRemainder(dividingBy: Self.period) / Self.period)
                HStack(alignment: .top, spacing: Self.gap) {
                    ForEach(0..<columns, id: \.self) { index in
                        let up = index.isMultiple(of: 2)
                        let travel = (up ? -progress : progress) * distance + (up ? distance / 2 : -distance / 2)
                        WallColumn(index: index, posters: posters, tileWidth: tileWidth,
                                   tilesPerColumn: Self.tilesPerColumn, gap: Self.gap)
                            .offset(y: travel + CGFloat(index % 3) * 40)
                    }
                }
                .frame(width: geo.size.width, height: geo.size.height, alignment: .center)
                .rotationEffect(.degrees(-8))
                .scaleEffect(1.15)
            }
        }
        .clipped()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// One column of tiles repeated twice so wrapping by one set has no seam; Equatable so the wall's drift doesn't
/// redraw the tiles.
private struct WallColumn: View, Equatable {
    let index: Int
    let posters: [String]
    let tileWidth: CGFloat
    let tilesPerColumn: Int
    let gap: CGFloat

    var body: some View {
        VStack(spacing: gap) {
            ForEach(0..<(tilesPerColumn * 2), id: \.self) { row in
                tile(index * tilesPerColumn + row % tilesPerColumn)
            }
        }
    }

    private func tile(_ number: Int) -> some View {
        let shape = RoundedRectangle(cornerRadius: tileWidth * 0.09, style: .continuous)
        return ZStack {
            OnboardingScene(number: number)
            if !posters.isEmpty {
                RemoteImage(url: posters[number % posters.count]) { Color.clear }
            }
        }
        .frame(width: tileWidth, height: tileWidth * 1.5)
        .clipShape(shape)
        .overlay(shape.strokeBorder(.white.opacity(0.1)))
    }
}

/// A small landscape poster: sky, a sun or moon, and three ridges, city blocks or waves. The same number always draws
/// the same picture.
private struct OnboardingScene: View {
    let number: Int

    var body: some View {
        Canvas { context, size in
            var state = UInt64(number) &* 2654435761 &+ 97
            func random(_ range: ClosedRange<Double>) -> Double {
                state = state &* 6364136223846793005 &+ 1442695040888963407
                return range.lowerBound + Double((state >> 33) % 10_000) / 10_000 * (range.upperBound - range.lowerBound)
            }
            // Golden-ratio steps keep neighbouring tiles far apart in colour.
            let hue = (Double(number) * 0.618034 + 0.58).truncatingRemainder(dividingBy: 1)
            func color(_ shift: Double, _ s: Double, _ b: Double) -> Color {
                Color(hue: (hue + shift).truncatingRemainder(dividingBy: 1), saturation: s, brightness: b)
            }
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(
                Gradient(colors: [color(0, 0.8, 0.22), color(0.1, 0.65, 0.62), color(0.42, 0.55, 0.95)]),
                startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height * 0.85)))

            let radius = size.width * random(0.13...0.3)
            let center = CGPoint(x: size.width * random(0.3...0.7), y: size.height * random(0.3...0.48))
            let glow = CGRect(x: center.x - radius * 2.6, y: center.y - radius * 2.6, width: radius * 5.2, height: radius * 5.2)
            context.fill(Path(ellipseIn: glow), with: .radialGradient(
                Gradient(colors: [color(0.42, 0.3, 1).opacity(0.6), .clear]), center: center, startRadius: 0, endRadius: radius * 2.6))
            context.fill(Path(ellipseIn: CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2)),
                         with: .color(color(0.42, 0.22, 1)))

            for layer in 0..<3 {
                let top = size.height * (0.56 + 0.13 * Double(layer))
                var path = Path()
                path.move(to: CGPoint(x: 0, y: size.height))
                switch number % 3 {
                case 0:   // peaks
                    for step in 0...8 { path.addLine(to: CGPoint(x: size.width * Double(step) / 8, y: top - size.height * random(0...0.15))) }
                case 1:   // city
                    var x = 0.0
                    while x < size.width {
                        let width = size.width * random(0.09...0.2), y = top - size.height * random(0...0.18)
                        path.addLine(to: CGPoint(x: x, y: y))
                        x += width
                        path.addLine(to: CGPoint(x: x, y: y))
                    }
                default:  // dunes
                    var last = CGPoint(x: 0, y: top - size.height * random(0...0.1))
                    path.addLine(to: last)
                    for step in 1...3 {
                        let next = CGPoint(x: size.width * Double(step) / 3, y: top - size.height * random(0...0.1))
                        let middle = (last.x + next.x) / 2
                        path.addCurve(to: next, control1: CGPoint(x: middle, y: last.y), control2: CGPoint(x: middle, y: next.y))
                        last = next
                    }
                }
                path.addLine(to: CGPoint(x: size.width * 1.2, y: size.height))
                path.closeSubpath()
                context.fill(path, with: .color(color(0.08 - 0.04 * Double(layer), 0.7, 0.4 - 0.16 * Double(layer))))
            }
        }
    }
}
