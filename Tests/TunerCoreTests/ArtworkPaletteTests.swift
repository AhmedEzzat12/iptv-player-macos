import Foundation
import Testing
@testable import TunerCore

@Suite struct ArtworkPaletteTests {
    private func pixels(_ runs: [(count: Int, r: UInt8, g: UInt8, b: UInt8)]) -> [UInt8] {
        runs.flatMap { run in (0..<run.count).flatMap { _ in [run.r, run.g, run.b, 255] } }
    }

    @Test func picksTheVividColourOverALargerGreyArea() throws {
        let color = try #require(ArtworkPalette.ambient(rgba: pixels([(700, 90, 90, 90), (300, 200, 40, 30)])))
        #expect(color.red > color.green * 1.5 && color.red > color.blue * 1.5)
    }

    @Test func opposingColoursDontAverageToMud() throws {
        let color = try #require(ArtworkPalette.ambient(rgba: pixels([(600, 30, 60, 220), (400, 230, 200, 20)])))
        #expect(color.blue > color.red * 1.5)
    }

    @Test func hasNoColourForGreyscaleOrEmptyPictures() {
        #expect(ArtworkPalette.ambient(rgba: pixels([(500, 20, 20, 20), (500, 230, 230, 230)])) == nil)
        #expect(ArtworkPalette.ambient(rgba: []) == nil)
        #expect(ArtworkPalette.ambient(rgba: [UInt8](repeating: 0, count: 400)) == nil)   // transparent
    }

    /// White text goes on top: even the brightest artwork gives a colour dark enough to read it on (WCAG AA, 4.5:1).
    @Test(arguments: [(255, 255, 0), (0, 255, 255), (255, 140, 160), (0, 255, 0), (40, 0, 90)] as [(UInt8, UInt8, UInt8)])
    func staysReadableUnderWhiteText(_ c: (UInt8, UInt8, UInt8)) throws {
        let color = try #require(ArtworkPalette.ambient(rgba: pixels([(1000, c.0, c.1, c.2)])))
        #expect(1.05 / (color.luminance + 0.05) >= 4.5)
    }
}
