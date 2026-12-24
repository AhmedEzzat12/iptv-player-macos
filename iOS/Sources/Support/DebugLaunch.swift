#if DEBUG
import Foundation
import TunerCore
import UIKit

/// Development hook for scripted end-to-end tests in the simulator (Debug builds only):
///   xcrun simctl launch booted <bundle id> -TunerDebugPlayMovie "Matroska Nights"
///   xcrun simctl launch booted <bundle id> -TunerDebugPlayChannel "Tuner News" [-TunerDebugEngine mpv]
///   xcrun simctl launch booted <bundle id> -TunerDebugBanners YES
/// Waits for the library, then plays the first match full screen, so each engine can be checked without tapping.
/// iCloud sync reads `-TunerSyncDir <path>` itself (`CloudSyncController`): a plain folder shared with a scratch Mac
/// app, instead of a folder picked in Files.
@MainActor
enum DebugLaunch {
    static func run(_ model: AppModel) async {
        let defaults = UserDefaults.standard
        // -TunerDebugAddM3U <url>: adds the playlist once (skipped when a source already has that URL).
        if let m3u = defaults.string(forKey: "TunerDebugAddM3U") {
            for _ in 0..<20 where !model.sourcesLoaded { try? await Task.sleep(for: .milliseconds(250)) }
            if !model.sources.contains(where: { $0.url == m3u }) {
                NSLog("TunerDebug: adding playlist %@", m3u)
                model.addSource(Source(name: URL(string: m3u)?.host() ?? "Debug", kind: .m3u, url: m3u))
                for _ in 0..<240 where model.showsOnboarding {
                    try? await Task.sleep(for: .milliseconds(250))
                    if !model.isSyncing { model.finishOnboarding() }
                }
            }
        }
        // -TunerDebugAddLink <link or message>: what onboarding's paste field would add (stays in onboarding).
        if let text = defaults.string(forKey: "TunerDebugAddLink"), let input = ProviderInput.parse(text), input.isComplete {
            for _ in 0..<20 where !model.sourcesLoaded { try? await Task.sleep(for: .milliseconds(250)) }
            if model.sources.isEmpty { model.addSource(input.source()) }
        }
        // -TunerDebugBanners YES: shows sample banners (an error, one with a button), for checking their layout.
        if defaults.bool(forKey: "TunerDebugBanners") {
            try? await Task.sleep(for: .seconds(2))
            model.notify(Banner(symbol: "bell.fill", title: "Reminder set", message: "Evening News · 8:00 PM"))
            try? await Task.sleep(for: .seconds(1))
            model.notify(Banner(symbol: "exclamationmark.triangle.fill", title: "Couldn't refresh Test Kit",
                                message: "The server didn't answer. Check your connection and try again.", isError: true))
            try? await Task.sleep(for: .seconds(1))
            model.notify(Banner(symbol: "arrow.down.circle.fill", title: "Downloaded “Matroska Nights”",
                                message: "Ready to watch offline.", actionTitle: "Play", action: {}))
        }
        let movieName = defaults.string(forKey: "TunerDebugPlayMovie")
        let channelName = defaults.string(forKey: "TunerDebugPlayChannel")
        guard movieName != nil || channelName != nil else { return }
        // The library may still be syncing on a first launch: retry for up to 60 s.
        for _ in 0..<120 {
            if let movieName, let movie = try? await model.db.movies(search: movieName, limit: 1).first {
                NSLog("TunerDebug: playing movie %@", movie.name)
                await model.play(movie: movie, fromStart: true)
                await report(model)
                return
            }
            if let channelName, let channel = try? await model.db.channels(scope: .all, search: channelName, limit: 1).first {
                NSLog("TunerDebug: playing channel %@", channel.displayName)
                model.play(channel, fullWindow: true)
                await report(model)
                return
            }
            try? await Task.sleep(for: .milliseconds(500))
        }
        NSLog("TunerDebug: nothing matched %@", movieName ?? channelName ?? "")
    }

    /// Logs what's playing every 6 s (for `-TunerDebugReportSeconds`, default 12): engine, phase, position,
    /// picture size and codecs, plus whether the app is in the background.
    private static func report(_ model: AppModel) async {
        let seconds = max(12, UserDefaults.standard.integer(forKey: "TunerDebugReportSeconds"))
        for second in stride(from: 6, through: seconds, by: 6) {
            try? await Task.sleep(for: .seconds(6))
            let slot = model.player.main
            let s = slot.snapshot
            let state = UIApplication.shared.applicationState == .background ? "background" : "foreground"
            NSLog("TunerDebug: t+%ds [%@] engine=%@ phase=%@ position=%.1f video=%@ vcodec=%@ acodec=%@ hw=%@",
                  second, state, slot.engineName, String(describing: slot.phase), s.position ?? -1,
                  s.videoSize.map { "\(Int($0.width))x\(Int($0.height))" } ?? "none",
                  s.videoCodec ?? "?", s.audioCodec ?? "?", s.hardwareDecoder ?? "?")
        }
    }
}
#endif
