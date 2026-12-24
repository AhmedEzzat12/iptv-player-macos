// Draws cinematic posters and backdrops for the test kit (original, procedural art: no real titles or logos), so
// screenshots show the app the way a real library looks. make_media.sh's own pictures stay the default: they carry
// their titles in large letters, which end-to-end tests rely on.
//   swift scripts/testkit/make_art.swift <spec.json> <img folder>
// spec.json: [{"file": "movie-1001", "title": "Night Harbour", "scene": "city", "hue": 0.6}]
// Scenes: peaks, city, dunes, sea, forest, space.
import AppKit

struct Spec: Decodable { let file: String; let title: String; let scene: String; let hue: Double }

guard CommandLine.arguments.count == 3 else { fatalError("usage: make_art.swift <spec.json> <img folder>") }
let specs = try JSONDecoder().decode([Spec].self, from: Data(contentsOf: URL(fileURLWithPath: CommandLine.arguments[1])))
let folder = URL(fileURLWithPath: CommandLine.arguments[2])

/// Seeded, so a title always gets the same picture.
struct Seeded: RandomNumberGenerator {
    var state: UInt64
    mutating func next() -> UInt64 {
        state = state &* 6364136223846793005 &+ 1442695040888963407
        return state ^ (state >> 29)
    }
}

func color(_ h: Double, _ s: Double, _ b: Double, _ a: Double = 1) -> NSColor {
    NSColor(hue: (h + 2).truncatingRemainder(dividingBy: 1), saturation: s, brightness: b, alpha: a)
}

/// A jagged or rolling ridge line across the picture, filled down to the bottom.
func ridge(_ r: CGRect, base: Double, height: Double, steps: Int, smooth: Bool, _ rng: inout Seeded) -> NSBezierPath {
    let path = NSBezierPath()
    path.move(to: CGPoint(x: r.minX, y: r.minY))
    var last = CGPoint(x: r.minX, y: r.height * (base + Double.random(in: 0...height, using: &rng)))
    path.line(to: last)
    for i in 1...steps {
        let p = CGPoint(x: r.width * Double(i) / Double(steps), y: r.height * (base + Double.random(in: 0...height, using: &rng)))
        if smooth {
            let mid = (last.x + p.x) / 2
            path.curve(to: p, controlPoint1: CGPoint(x: mid, y: last.y), controlPoint2: CGPoint(x: mid, y: p.y))
        } else {
            path.line(to: p)
        }
        last = p
    }
    path.line(to: CGPoint(x: r.maxX, y: r.minY))
    path.close()
    return path
}

func draw(_ spec: Spec, size: CGSize, withTitle: Bool) -> Data {
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: Int(size.width), pixelsHigh: Int(size.height),
                               bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false,
                               colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
    NSGraphicsContext.saveGraphicsState()
    NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
    let r = CGRect(origin: .zero, size: size)
    var rng = Seeded(state: spec.file.utf8.reduce(7) { $0 &* 31 &+ UInt64($1) })
    let h = spec.hue, warm = h + 0.42

    NSGradient(colors: [color(warm, 0.62, 0.98), color(h + 0.12, 0.62, 0.68), color(h, 0.78, 0.2)])!.draw(in: r, angle: 90)
    for _ in 0..<(spec.scene == "space" ? 260 : 70) {
        let d = Double.random(in: 1...3.2, using: &rng) * size.height / 900
        color(0, 0, 1, .random(in: 0.2...0.9, using: &rng)).setFill()
        NSBezierPath(ovalIn: CGRect(x: .random(in: 0...size.width, using: &rng),
                                    y: size.height * .random(in: 0.55...1, using: &rng), width: d, height: d)).fill()
    }

    // The light source, with its glow.
    let unit = min(size.width, size.height)
    let radius = unit * (spec.scene == "space" ? 0.34 : 0.17)
    let sun = CGPoint(x: size.width * (withTitle ? 0.5 : 0.68), y: size.height * (withTitle ? 0.62 : 0.56))
    NSGradient(colors: [color(warm, 0.35, 1, 0.75), color(warm, 0.5, 1, 0)])!
        .draw(fromCenter: sun, radius: 0, toCenter: sun, radius: radius * 3.2, options: [])
    let disc = NSBezierPath(ovalIn: CGRect(x: sun.x - radius, y: sun.y - radius, width: radius * 2, height: radius * 2))
    NSGradient(colors: [color(warm, 0.55, 1), color(warm, 0.12, 1)])!.draw(in: disc, angle: 70)
    if spec.scene == "space" {
        for i in 0..<5 {
            let ring = NSBezierPath()
            let w = radius * (3 + Double(i) * 0.16)
            ring.appendOval(in: CGRect(x: -w / 2, y: -w * 0.09, width: w, height: w * 0.18))
            var t = AffineTransform(translationByX: sun.x, byY: sun.y)
            t.rotate(byDegrees: -18)
            ring.transform(using: t)
            color(h + 0.1, 0.25, 1, 0.55 - Double(i) * 0.09).setStroke()
            ring.lineWidth = unit * 0.005
            ring.stroke()
        }
    }

    // Four layers, each nearer and darker than the last.
    for layer in 0..<4 {
        let depth = Double(layer) / 3
        let fill = color(h + 0.1 * (1 - depth), 0.55 + 0.25 * depth, 0.5 - 0.44 * depth)
        let base = (spec.scene == "space" ? 0.2 : 0.4) - 0.11 * Double(layer)
        fill.setFill()
        switch spec.scene {
        case "city":
            var x = -10.0
            while x < size.width {
                let w = unit * .random(in: 0.05...0.13, using: &rng)
                let top = size.height * (base + .random(in: 0...0.22, using: &rng))
                fill.setFill()
                NSBezierPath(rect: CGRect(x: x, y: 0, width: w, height: top)).fill()
                if layer > 0 {
                    for _ in 0..<12 {
                        color(warm, 0.5, 1, .random(in: 0.1...0.8, using: &rng)).setFill()
                        NSBezierPath(rect: CGRect(x: x + w * .random(in: 0.1...0.8, using: &rng),
                                                  y: top * .random(in: 0.2...0.95, using: &rng), width: w * 0.08, height: w * 0.1)).fill()
                    }
                }
                x += w * .random(in: 0.9...1.25, using: &rng)
            }
        case "forest":
            ridge(r, base: base - 0.1, height: 0.06, steps: 6, smooth: true, &rng).fill()
            var x = -20.0
            while x < size.width {
                let w = unit * .random(in: 0.07...0.14, using: &rng) * (0.6 + depth)
                let foot = size.height * (base - 0.08), top = foot + w * .random(in: 2...3.2, using: &rng)
                let tree = NSBezierPath()
                tree.move(to: CGPoint(x: x, y: foot))
                tree.line(to: CGPoint(x: x + w / 2, y: top))
                tree.line(to: CGPoint(x: x + w, y: foot))
                tree.line(to: CGPoint(x: x + w, y: 0))
                tree.line(to: CGPoint(x: x, y: 0))
                tree.close()
                tree.fill()
                x += w * .random(in: 0.45...0.9, using: &rng)
            }
        case "sea":
            NSBezierPath(rect: CGRect(x: 0, y: 0, width: size.width, height: size.height * base)).fill()
            for _ in 0..<22 {
                let w = unit * .random(in: 0.05...0.3, using: &rng)
                color(warm, 0.4, 1, .random(in: 0.1...0.4, using: &rng)).setFill()
                NSBezierPath(rect: CGRect(x: sun.x - w / 2 + unit * .random(in: -0.16...0.16, using: &rng),
                                          y: size.height * base * .random(in: 0.3...1, using: &rng), width: w, height: unit * 0.004)).fill()
            }
        case "dunes", "space":
            ridge(r, base: base - 0.05, height: 0.14, steps: 3, smooth: true, &rng).fill()
        default:
            ridge(r, base: base, height: 0.2 - 0.03 * Double(layer), steps: 9 + layer * 3, smooth: false, &rng).fill()
        }
    }

    if withTitle {
        NSGradient(colors: [color(h, 0.8, 0.04, 0.9), color(h, 0.8, 0.04, 0)])!
            .draw(in: CGRect(x: 0, y: 0, width: size.width, height: size.height * 0.5), angle: 90)
        let style = NSMutableParagraphStyle()
        style.alignment = .center
        style.lineHeightMultiple = 0.86
        var points = size.width * 0.16
        var text: NSAttributedString
        var box: CGRect
        repeat {
            let font = NSFont.systemFont(ofSize: points, weight: .black, width: spec.hue < 0.5 ? .condensed : .expanded)
            text = NSAttributedString(string: spec.title.uppercased(),
                                      attributes: [.font: font, .foregroundColor: NSColor.white, .paragraphStyle: style])
            box = text.boundingRect(with: CGSize(width: size.width * 0.86, height: size.height), options: .usesLineFragmentOrigin)
            points *= 0.94
            let widest = spec.title.uppercased().split(separator: " ")
                .map { NSAttributedString(string: String($0), attributes: [.font: font]).size().width }.max() ?? 0
            if widest <= size.width * 0.86, box.height < size.height * 0.3 { break }
        } while points > 12
        text.draw(with: CGRect(x: size.width * 0.07, y: size.height * 0.07, width: size.width * 0.86, height: box.height),
                  options: .usesLineFragmentOrigin)
    }
    NSGraphicsContext.restoreGraphicsState()
    return rep.representation(using: .png, properties: [:])!
}

for sub in ["poster", "backdrop"] {
    try FileManager.default.createDirectory(at: folder.appendingPathComponent(sub), withIntermediateDirectories: true)
}
for spec in specs {
    try draw(spec, size: CGSize(width: 600, height: 900), withTitle: true).write(to: folder.appendingPathComponent("poster/\(spec.file).png"))
    try draw(spec, size: CGSize(width: 1920, height: 1080), withTitle: false).write(to: folder.appendingPathComponent("backdrop/\(spec.file).png"))
}
print("Drew \(specs.count) titles into \(folder.path)")
