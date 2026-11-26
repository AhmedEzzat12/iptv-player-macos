#if os(macOS)
import AppKit
#else
import UIKit
#endif
#if os(macOS) && !TUNER_APP_STORE
import CMPV
#else
import Libmpv
#endif
import TunerCore

/// libmpv playback engine (fallback for streams AVFoundation can't open: raw MPEG-TS over HTTP,
/// MKV, unusual codecs, udp/rtmp). Renders through the libmpv OpenGL render API into
/// `MPVVideoLayer`; libmpv is loaded at runtime through the CMPV shim.
@MainActor
final class MPVEngine: PlaybackEngine {
    // MARK: Library loading

    nonisolated private static let libraryLock = NSLock()
    nonisolated(unsafe) private static var libraryLoaded: Bool?

    /// Loads libmpv via the CMPV shim (`cmpv_load`) once; thread-safe; returns cached result afterwards.
    nonisolated static func loadLibrary(candidates: [String]) -> Bool {
        libraryLock.lock()
        defer { libraryLock.unlock() }
        if let libraryLoaded { return libraryLoaded }
        let copies = candidates.map { strdup($0) }
        defer { copies.forEach { free($0) } }
        let paths: [UnsafePointer<CChar>?] = copies.map { $0.map { UnsafePointer($0) } }
        let loaded = paths.withUnsafeBufferPointer { cmpv_load($0.baseAddress, Int32($0.count)) } == 1
        libraryLoaded = loaded
        return loaded
    }

    // MARK: State

    var name: String { "mpv" }
    let view: NSView
    var onEvent: ((EngineEvent) -> Void)?

    private let handle: OpaquePointer
    private let renderer: MPVRenderer
    private let pump: MPVEventPump
    /// Bumped by every load/stop; events from older generations are dropped.
    private var generation: UInt64 = 0
    private var isShutDown = false

    /// nil if libmpv isn't loaded or mpv_create/initialize fails.
    init?(prefs: Preferences) {
        guard cmpv_is_loaded() != 0 else { return nil }
        // libmpv refuses to start (mpv_create returns NULL) under a non-C numeric locale.
        setlocale(LC_NUMERIC, "C")
        let userOptions = prefs.parsedMPVOptions
        var created = MPVEngine.makeCore(prefs: prefs, userOptions: userOptions)
        if created == nil, !userOptions.isEmpty {
            // A bad line in the advanced options box shouldn't take mpv down entirely.
            NSLog("Tuner: mpv failed to initialize with the advanced options; retrying without them")
            created = MPVEngine.makeCore(prefs: prefs, userOptions: [])
        }
        guard let handle = created else { return nil }
        if MPVEngine.audioFilters == nil { MPVEngine.audioFilters = MPVEngine.probeAudioFilters(handle) }
        mpv_request_log_messages(handle, "warn")

        guard let renderer = MPVRenderer(handle: handle) else {
            mpv_terminate_destroy(handle)
            return nil
        }
        self.handle = handle
        self.renderer = renderer
        self.pump = MPVEventPump(handle: handle)
        self.view = MPVVideoView(videoLayer: MPVVideoLayer(renderer: renderer))
        pump.owner = self
        pump.start()
    }

    /// Creates and initializes an mpv core with Tuner's options (+ the user's advanced options).
    private static func makeCore(prefs: Preferences, userOptions: [(String, String)]) -> OpaquePointer? {
        guard let handle = mpv_create() else { return nil }
        func option(_ name: String, _ value: String) {
            let result = mpv_set_option_string(handle, name, value)
            if result < 0 {
                NSLog("Tuner: mpv option %@=%@ rejected: %s", name, value, mpv_error_string(result))
            }
        }
        option("vo", "libmpv")
        #if os(macOS)
        option("hwdec", prefs.hardwareDecoding ? "auto-safe" : "no")
        // AVFoundation audio output first. mpv's CoreAudio output (0.41) registers a device-change listener that
        // CoreAudio can still call after the output is torn down: when an audio device appears or disappears as
        // playback stops (Bluetooth/AirPods switching profile), the queued callback logs through the freed output and
        // the app crashes (TestFlight 1.9.4 (133), `hotplug_cb` in "HALC_ProxyNotification Call Listener Queue").
        // The AVFoundation output has no such listener. CoreAudio stays as the fallback; the advanced box can override.
        option("ao", "avfoundation,coreaudio")
        #elseif targetEnvironment(simulator)
        // The simulator's VideoToolbox corrupts HEVC (blocks, smears) and isn't the real hardware anyway.
        option("hwdec", "no")
        #else
        // iOS: VideoToolbox frames mapped straight into the OpenGL ES render context came out as a solid colour
        // (in the simulator), so decode in hardware and copy the frames back for upload, as AerioTV does on iPhone.
        option("hwdec", prefs.hardwareDecoding ? "videotoolbox-copy" : "no")
        #endif
        option("keep-open", "yes")
        option("idle", "yes")
        option("input-default-bindings", "no")
        option("input-vo-keyboard", "no")
        option("osc", "no")
        option("terminal", "no")
        option("config", "no")
        option("ytdl", "no")
        option("audio-client-name", Distribution.appName)
        option("cache", "yes")
        option("demuxer-max-bytes", "\(max(prefs.bufferMegabytes, 1))MiB")
        option("demuxer-max-back-bytes", "\(max(prefs.timeshiftMegabytes, 0))MiB")
        option("network-timeout", "15")
        option("stream-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_delay_max=5,reconnect_on_network_error=1")
        option("volume-max", "100")
        option("volume", format(min(max(prefs.volume, 0), PlayerSlot.maxVolume)))
        for (name, value) in userOptions {
            option(name, value) // user-supplied; failures are logged and ignored
        }
        // Never let the advanced box replace the embedded video output or make the core quit when idle.
        option("vo", "libmpv")
        option("idle", "yes")
        #if TUNER_APP_STORE
        // No Lua scripts at all in the Mac App Store app (set after the advanced box, so it can't turn one back on).
        // MPVKit's Mac build includes LuaJIT, and under the hardened runtime (no JIT entitlement) the code it compiles
        // sits in an unsigned page: macOS kills the app the moment it runs (TestFlight 1.9.3 (127) crashed on every
        // play). load-scripts only covers script folders; the built-in scripts have their own switches.
        option("load-scripts", "no")
        option("scripts", "")
        for script in ["osc", "ytdl", "load-stats-overlay", "load-console", "load-osd-console", "load-auto-profiles",
                       "load-select", "load-positioning", "load-commands", "load-context-menu"] {
            option(script, "no")
        }
        #endif

        let result = mpv_initialize(handle)
        guard result >= 0 else {
            NSLog("Tuner: mpv_initialize failed: %s", mpv_error_string(result))
            mpv_terminate_destroy(handle)
            return nil
        }
        return handle
    }

    deinit {
        // Normally `shutdown()` already ran; this keeps a dropped engine from leaking a playing core.
        MPVEngine.teardown(renderer: renderer, pump: pump)
    }

    /// Frees the render context (render queue, GL context current), then destroys the core off the
    /// main thread (event queue, so it can't race the event drain). Idempotent.
    nonisolated private static func teardown(renderer: MPVRenderer, pump: MPVEventPump) {
        guard pump.markTornDown() else { return }
        renderer.queue.async {
            renderer.destroy()
            pump.queue.async { pump.terminate() }
        }
    }

    fileprivate func receive(_ event: EngineEvent, generation eventGeneration: UInt64) {
        guard !isShutDown, eventGeneration == generation else { return }
        onEvent?(event)
    }

    // MARK: PlaybackEngine

    func load(_ stream: PlayableStream, startAt: Double?) {
        guard !isShutDown else { return }
        generation &+= 1
        let gen = generation
        pump.begin(generation: gen, startAt: startAt.flatMap { $0 > 0 ? $0 : nil })

        let userAgent = stream.userAgent.trimmingCharacters(in: .whitespacesAndNewlines)
        command(["set", "user-agent", userAgent.isEmpty ? "libmpv" : userAgent])
        // change-list append takes the header verbatim (no list splitting on commas).
        command(["change-list", "http-header-fields", "clr", ""])
        if let referrer = stream.referrer?.trimmingCharacters(in: .whitespacesAndNewlines), !referrer.isEmpty {
            command(["change-list", "http-header-fields", "append", "Referer: \(referrer)"])
        }
        command(["set", "pause", "no"])
        let target = stream.url.isFileURL ? stream.url.path : stream.url.absoluteString
        let result = command(["loadfile", target, "replace"], replyID: gen)
        if result < 0 {
            let message = MPVEventPump.friendlyMessage(for: result, httpCode: nil)
            DispatchQueue.main.async { [weak self] in self?.receive(.failed(message), generation: gen) }
        }
    }

    func stop() {
        guard !isShutDown else { return }
        generation &+= 1
        pump.begin(generation: generation, startAt: nil)
        command(["stop"])
    }

    func setPaused(_ paused: Bool) {
        command(["set", "pause", paused ? "yes" : "no"])
    }

    func seek(to seconds: Double) {
        command(["seek", MPVEngine.format(max(seconds, 0)), "absolute"])
    }

    func seek(by delta: Double) {
        command(["seek", MPVEngine.format(delta), "relative"])
    }

    func setVolume(_ volume: Double) {
        command(["set", "volume", MPVEngine.format(min(max(volume, 0), PlayerSlot.maxVolume))])
    }

    func setMuted(_ muted: Bool) {
        command(["set", "mute", muted ? "yes" : "no"])
    }

    func setRate(_ rate: Double) {
        command(["set", "speed", MPVEngine.format(min(max(rate, 0.01), 100))])
    }

    func setAspect(_ aspect: VideoAspect) {
        switch aspect {
        case .fit:
            command(["set", "keepaspect", "yes"])
            command(["set", "panscan", "0"])
            command(["set", "video-aspect-override", "no"])
        case .fill:
            command(["set", "keepaspect", "yes"])
            command(["set", "video-aspect-override", "no"])
            command(["set", "panscan", "1"])
        case .stretch:
            command(["set", "panscan", "0"])
            command(["set", "video-aspect-override", "no"])
            command(["set", "keepaspect", "no"])
        case .ratio16x9, .ratio4x3:
            command(["set", "keepaspect", "yes"])
            command(["set", "panscan", "0"])
            command(["set", "video-aspect-override", aspect == .ratio16x9 ? "16:9" : "4:3"])
        }
        #if os(iOS)
        (view as? MPVVideoView)?.setAspect(aspect)
        #endif
    }

    #if os(iOS)
    /// The video's displayed size changed (new file or track, aspect override): iPhone/iPad frames take its shape.
    fileprivate func videoShapeChanged(_ size: CGSize) {
        (view as? MPVVideoView)?.setVideoShape(size)
    }
    #endif

    func snapshot() -> EngineSnapshot {
        var s = EngineSnapshot()
        guard !isShutDown else {
            s.isIdle = true
            return s
        }
        s.position = double("time-pos")
        s.duration = double("duration")
        s.isPaused = flag("pause") ?? false
        s.isBuffering = flag("paused-for-cache") ?? false
        s.isIdle = flag("idle-active") ?? false
        s.reachedEnd = flag("eof-reached") ?? false
        s.bufferedEnd = double("demuxer-cache-time")
        s.bufferedSeconds = double("demuxer-cache-duration")
        if let w = int("video-params/w"), let h = int("video-params/h"), w > 0, h > 0 {
            s.videoSize = CGSize(width: Double(w), height: Double(h))
        }
        s.videoCodec = string("video-format") ?? string("video-codec")
        s.audioCodec = string("audio-codec-name")
        s.fps = double("estimated-vf-fps") ?? double("container-fps")
        s.videoBitrate = double("video-bitrate")
        s.audioBitrate = double("audio-bitrate")
        if let hw = string("hwdec-current"), hw != "no" { s.hardwareDecoder = hw }
        s.droppedFrames = int("frame-drop-count").map { Int($0) }
        s.isSeekable = flag("seekable") ?? false
        s.networkSpeed = double("cache-speed")
        return s
    }

    func audioTracks() -> [MediaTrack] { tracks(ofType: "audio") }

    func subtitleTracks() -> [MediaTrack] { tracks(ofType: "sub") }

    func selectAudioTrack(_ id: Int) {
        command(["set", "aid", String(id)])
    }

    func selectSubtitleTrack(_ id: Int?) {
        command(["set", "sid", id.map(String.init) ?? "no"])
    }

    // MARK: Audio enhancements

    /// FFmpeg filters (of `MPVAudioFilterChain.filterNames`) this libmpv has; probed once, on the first core.
    private(set) static var audioFilters: Set<String>?
    /// What mpv can apply here (Homebrew's mpv: all three; MPVKit on iPhone/iPad: Dialogue Boost only).
    static var supportedAudioEnhancements: Set<AudioEnhancement> {
        MPVAudioFilterChain.supported(by: audioFilters ?? [])
    }
    private var audioChain = MPVAudioFilterChain.Chain.empty
    var appliedAudioEnhancements: Set<AudioEnhancement> { audioChain.applied }

    /// mpv validates `af` entry names when the option is set, so setting each filter on the idle core tells whether
    /// the FFmpeg build has it. The user's own `af` (advanced options) is put back afterwards.
    private static func probeAudioFilters(_ handle: OpaquePointer) -> Set<String> {
        let saved = mpv_get_property_string(handle, "af").map { raw -> String in
            defer { mpv_free(raw) }
            return String(cString: raw)
        }
        var found = Set<String>()
        for name in MPVAudioFilterChain.filterNames where mpv_set_property_string(handle, "af", "lavfi-\(name)") >= 0 {
            found.insert(name)
        }
        mpv_set_property_string(handle, "af", saved ?? "")
        let missing = Set(MPVAudioFilterChain.filterNames).subtracting(found).sorted()
        if !missing.isEmpty { NSLog("Tuner: mpv's FFmpeg lacks audio filters %@", missing.joined(separator: ", ")) }
        return found
    }

    /// Replaces Tuner's labelled entries in `af` (the user's own filters stay). mpv re-creates the audio filters
    /// without reopening the stream; the chain persists across loads.
    func setAudioEnhancements(_ settings: AudioEnhancementSettings) {
        let chain = MPVAudioFilterChain.build(settings, available: MPVEngine.audioFilters ?? [])
        guard chain != audioChain else { return }
        if !audioChain.value.isEmpty {
            command(["af", "remove", MPVAudioFilterChain.labels.map { "@" + $0 }.joined(separator: ",")])
        }
        if !chain.value.isEmpty { command(["af", "add", chain.value]) }
        audioChain = chain
    }

    func shutdown() {
        guard !isShutDown else { return }
        isShutDown = true
        generation &+= 1
        onEvent = nil
        pump.begin(generation: generation, startAt: nil)
        MPVEngine.teardown(renderer: renderer, pump: pump)
    }

    // MARK: - mpv helpers

    /// Queues a command asynchronously (never blocks the main thread on the mpv core).
    @discardableResult
    private func command(_ args: [String], replyID: UInt64 = 0) -> Int32 {
        guard !isShutDown else { return MPV_ERROR_UNINITIALIZED.rawValue }
        return args.withCStringArray { mpv_command_async(handle, replyID, $0) }
    }

    private static func format(_ value: Double) -> String {
        String(format: "%.3f", locale: Locale(identifier: "en_US_POSIX"), value)
    }

    private func double(_ name: String) -> Double? {
        var value = 0.0
        return mpv_get_property(handle, name, MPV_FORMAT_DOUBLE, &value) >= 0 && value.isFinite ? value : nil
    }

    private func int(_ name: String) -> Int64? {
        var value: Int64 = 0
        return mpv_get_property(handle, name, MPV_FORMAT_INT64, &value) >= 0 ? value : nil
    }

    private func flag(_ name: String) -> Bool? {
        var value: Int32 = 0
        return mpv_get_property(handle, name, MPV_FORMAT_FLAG, &value) >= 0 ? value != 0 : nil
    }

    private func string(_ name: String) -> String? {
        guard let raw = mpv_get_property_string(handle, name) else { return nil }
        defer { mpv_free(raw) }
        let value = String(cString: raw)
        return value.isEmpty ? nil : value
    }

    func chapters() async -> [ChapterMark] {
        guard !isShutDown else { return [] }
        var node = mpv_node()
        guard mpv_get_property(handle, "chapter-list", MPV_FORMAT_NODE, &node) >= 0 else { return [] }
        defer { mpv_free_node_contents(&node) }
        guard let list = MPVNode.decode(node) as? [Any] else { return [] }
        return list.compactMap { entry -> ChapterMark? in
            guard let chapter = entry as? [String: Any], let time = chapter["time"] as? Double else { return nil }
            return ChapterMark(title: chapter["title"] as? String, start: time)
        }
    }

    private func tracks(ofType type: String) -> [MediaTrack] {
        guard !isShutDown else { return [] }
        var node = mpv_node()
        guard mpv_get_property(handle, "track-list", MPV_FORMAT_NODE, &node) >= 0 else { return [] }
        defer { mpv_free_node_contents(&node) }
        guard let list = MPVNode.decode(node) as? [Any] else { return [] }
        return list.compactMap { entry -> MediaTrack? in
            guard let track = entry as? [String: Any], track["type"] as? String == type,
                  let id = track["id"] as? Int64 else { return nil }
            return MediaTrack(
                id: Int(id),
                title: track["title"] as? String ?? "",
                language: track["lang"] as? String,
                codec: track["codec"] as? String,
                isSelected: track["selected"] as? Bool ?? false
            )
        }
    }
}

// MARK: - Event pump

/// Drains the mpv event queue on a private serial queue and forwards events for the current load
/// to the engine on the main thread. Passed to mpv as the wakeup callback context instead of the
/// main-actor engine.
final class MPVEventPump: @unchecked Sendable {
    let queue = DispatchQueue(label: "app.tuner.mpv.events", qos: .userInitiated)
    /// Read and written on the main thread only.
    weak var owner: MPVEngine?

    private let handle: OpaquePointer

    // Guarded by `lock` (written on main, read on the event queue).
    private let lock = NSLock()
    private var latestGeneration: UInt64 = 0
    private var pendingStartAt: Double?
    private var tornDown = false

    // Event-queue only.
    private var terminated = false
    /// Generation whose `loadfile` the core accepted, and the playlist entry it created.
    private var acceptedGeneration: UInt64 = .max
    private var acceptedEntry: Int64?
    private var startedEntry: Int64?
    private var httpCode: Int?
    private var reportedHTTPError = false

    init(handle: OpaquePointer) {
        self.handle = handle
    }

    func start() {
        mpv_set_wakeup_callback(handle, { ctx in
            // Called on arbitrary mpv threads: must not call into mpv here.
            guard let ctx else { return }
            let pump = Unmanaged<MPVEventPump>.fromOpaque(ctx).takeUnretainedValue()
            pump.queue.async { pump.drain() }
        }, Unmanaged.passUnretained(self).toOpaque())
        queue.async { self.drain() }
    }

    /// A new load (or stop) supersedes everything that came before it.
    func begin(generation: UInt64, startAt: Double?) {
        lock.lock()
        latestGeneration = generation
        pendingStartAt = startAt
        lock.unlock()
    }

    /// Returns true the first time only.
    func markTornDown() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        if tornDown { return false }
        tornDown = true
        return true
    }

    /// Destroys the core. Runs on `queue` after the render context was freed.
    func terminate() {
        guard !terminated else { return }
        terminated = true
        mpv_set_wakeup_callback(handle, nil, nil)
        mpv_terminate_destroy(handle)
    }

    private var currentGeneration: UInt64 {
        lock.lock()
        defer { lock.unlock() }
        return latestGeneration
    }

    private func takeStartAt() -> Double? {
        lock.lock()
        defer { lock.unlock() }
        let value = pendingStartAt
        pendingStartAt = nil
        return value
    }

    /// The generation an event about `entry` belongs to, or nil if it's stale.
    private func liveGeneration(entry: Int64?) -> UInt64? {
        let latest = currentGeneration
        guard acceptedGeneration == latest else { return nil }
        if let acceptedEntry, let entry, acceptedEntry != entry { return nil }
        return latest
    }

    private func drain() {
        while !terminated {
            guard let event = mpv_wait_event(handle, 0) else { return }
            let id = event.pointee.event_id
            if id == MPV_EVENT_NONE { return }
            if id == MPV_EVENT_SHUTDOWN { return }
            process(event.pointee)
        }
    }

    private func process(_ event: mpv_event) {
        switch event.event_id {
        case MPV_EVENT_COMMAND_REPLY:
            let gen = event.reply_userdata
            guard gen != 0, gen == currentGeneration else { return }
            if event.error < 0 {
                deliver(.failed(MPVEventPump.friendlyMessage(for: event.error, httpCode: nil)), gen)
                return
            }
            acceptedGeneration = gen
            acceptedEntry = nil
            startedEntry = nil
            httpCode = nil
            reportedHTTPError = false
            if let reply = event.data?.assumingMemoryBound(to: mpv_event_command.self).pointee,
               let result = MPVNode.decode(reply.result) as? [String: Any] {
                acceptedEntry = result["playlist_entry_id"] as? Int64
            }

        case MPV_EVENT_START_FILE:
            startedEntry = event.data?.assumingMemoryBound(to: mpv_event_start_file.self).pointee.playlist_entry_id

        case MPV_EVENT_FILE_LOADED:
            guard let gen = liveGeneration(entry: startedEntry) else { return }
            if let startAt = takeStartAt() {
                _ = ["seek", String(format: "%.3f", locale: Locale(identifier: "en_US_POSIX"), startAt), "absolute"]
                    .withCStringArray { mpv_command_async(handle, 0, $0) }
            }
            deliver(.loaded, gen)

        case MPV_EVENT_END_FILE:
            guard let info = event.data?.assumingMemoryBound(to: mpv_event_end_file.self).pointee,
                  let gen = liveGeneration(entry: info.playlist_entry_id) else { return }
            switch info.reason {
            case MPV_END_FILE_REASON_ERROR:
                deliver(.failed(MPVEventPump.friendlyMessage(for: info.error, httpCode: httpCode)), gen)
            case MPV_END_FILE_REASON_EOF:
                deliver(.ended, gen)
            default:
                break // stop/quit/redirect: superseded by another load or teardown
            }

        #if os(iOS)
        case MPV_EVENT_VIDEO_RECONFIG:
            var width: Int64 = 0, height: Int64 = 0
            mpv_get_property(handle, "video-out-params/dw", MPV_FORMAT_INT64, &width)
            mpv_get_property(handle, "video-out-params/dh", MPV_FORMAT_INT64, &height)
            // Video off (no track, or the PiP renderer switch): keep the last shape.
            guard width > 0, height > 0 else { return }
            let size = CGSize(width: Double(width), height: Double(height))
            DispatchQueue.main.async { [weak self] in self?.owner?.videoShapeChanged(size) }
        #endif

        case MPV_EVENT_LOG_MESSAGE:
            guard let message = event.data?.assumingMemoryBound(to: mpv_event_log_message.self).pointee,
                  let text = message.text.map({ String(cString: $0) }),
                  let code = MPVEventPump.httpStatus(in: text),
                  let gen = liveGeneration(entry: nil) else { return }
            httpCode = code
            if !reportedHTTPError {
                reportedHTTPError = true
                deliver(.httpError(code), gen)
            }

        default:
            break
        }
    }

    private func deliver(_ event: EngineEvent, _ generation: UInt64) {
        DispatchQueue.main.async { [weak self] in
            self?.owner?.receive(event, generation: generation)
        }
    }

    /// Extracts an HTTP status from FFmpeg/mpv log lines such as "HTTP error 404 Not Found" or
    /// "Server returned 403 Forbidden (access denied)" / "Server returned 5XX Server Error reply".
    static func httpStatus(in text: String) -> Int? {
        for marker in ["HTTP error ", "Server returned "] {
            guard let range = text.range(of: marker, options: .caseInsensitive) else { continue }
            let code = text[range.upperBound...].prefix(3)
            if code.uppercased() == "5XX" { return 500 }
            if code.uppercased() == "4XX" { return 400 }
            if code.count == 3, let value = Int(code), (400..<600).contains(value) { return value }
        }
        return nil
    }

    static func friendlyMessage(for error: Int32, httpCode: Int?) -> String {
        if let httpCode {
            switch httpCode {
            case 401: return "The server requires authorization for this stream (HTTP 401)."
            case 403: return "The server refused access to this stream (HTTP 403)."
            case 404: return "The stream wasn't found on the server (HTTP 404)."
            case 500..<600: return "The server had a problem delivering this stream (HTTP \(httpCode))."
            default: return "The server rejected this stream (HTTP \(httpCode))."
            }
        }
        switch mpv_error(rawValue: error) {
        case MPV_ERROR_LOADING_FAILED: return "The stream couldn't be opened. It may be offline or unreachable."
        case MPV_ERROR_UNKNOWN_FORMAT: return "This stream's format isn't recognised."
        case MPV_ERROR_NOTHING_TO_PLAY: return "The stream contains no playable audio or video."
        case MPV_ERROR_UNSUPPORTED: return "This stream uses a format that isn't supported."
        case MPV_ERROR_AO_INIT_FAILED: return "Audio output couldn't be started."
        case MPV_ERROR_VO_INIT_FAILED: return "Video output couldn't be started."
        default:
            let detail = String(cString: mpv_error_string(error))
            return "Playback failed (\(detail))."
        }
    }
}

private extension Array where Element == String {
    func withCStringArray<R>(_ body: (UnsafeMutablePointer<UnsafePointer<CChar>?>) -> R) -> R {
        let copies = map { strdup($0) }
        defer { copies.forEach { free($0) } }
        var pointers: [UnsafePointer<CChar>?] = copies.map { $0.map { UnsafePointer($0) } }
        pointers.append(nil)
        return pointers.withUnsafeMutableBufferPointer { body($0.baseAddress!) }
    }
}

/// Converts an `mpv_node` tree into Swift values (String, Bool, Int64, Double, [Any], [String: Any]).
private enum MPVNode {
    static func decode(_ node: mpv_node) -> Any? {
        switch node.format {
        case MPV_FORMAT_STRING, MPV_FORMAT_OSD_STRING:
            return node.u.string.map { String(cString: $0) }
        case MPV_FORMAT_FLAG:
            return node.u.flag != 0
        case MPV_FORMAT_INT64:
            return node.u.int64
        case MPV_FORMAT_DOUBLE:
            return node.u.double_
        case MPV_FORMAT_NODE_ARRAY:
            guard let list = node.u.list?.pointee, let values = list.values else { return [Any]() }
            return (0..<Int(list.num)).compactMap { decode(values[$0]) }
        case MPV_FORMAT_NODE_MAP:
            guard let list = node.u.list?.pointee, let values = list.values, let keys = list.keys else {
                return [String: Any]()
            }
            var map: [String: Any] = [:]
            for i in 0..<Int(list.num) {
                guard let key = keys[i], let value = decode(values[i]) else { continue }
                map[String(cString: key)] = value
            }
            return map
        default:
            return nil
        }
    }
}
