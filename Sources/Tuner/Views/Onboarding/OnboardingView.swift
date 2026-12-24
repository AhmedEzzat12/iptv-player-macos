#if os(macOS)
import AppKit
#else
import UIKit
#endif
import SwiftUI
import TunerCore
import UniformTypeIdentifiers

/// First run, over the whole window while there's no playlist: welcome, connect a provider, then watch the library
/// arrive. Stays up until "Start Watching" (`AppModel.showsOnboarding`).
struct OnboardingView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.tunerCompact) private var compact
    /// Opens Settings, for people who already sync through iCloud.
    let openSettings: () -> Void

    @ViewState private var connecting = false
    @ViewState private var pasted = ""
    @ViewState private var posters: [String] = []

    private enum Step: Hashable { case welcome, connect, progress }

    private var step: Step {
        if model.onboardingSourceId != nil { return .progress }
        return connecting ? .connect : .welcome
    }

    var body: some View {
        GeometryReader { geo in
            ZStack {
                backdrop(geo.size)
                ScrollView {
                    page
                        .frame(maxWidth: 440, alignment: .leading)
                        .padding(.horizontal, compact ? 24 : 56)
                        .padding(.vertical, compact ? 20 : 48)
                        .frame(maxWidth: .infinity, minHeight: geo.size.height, alignment: alignment)
                }
                .scrollBounceBehavior(.basedOnSize)
                #if os(iOS)
                .scrollDismissesKeyboard(.interactively)
                #endif
            }
        }
        .background(Color.black.ignoresSafeArea())
        // Always dark: it's artwork from edge to edge, whatever the Mac's appearance.
        .environment(\.colorScheme, .dark)
        .animation(.smooth(duration: 0.45), value: step)
        .task(id: model.libraryRevision) { await loadPosters() }
    }

    /// iPhone: text under the picture, and at the top while typing (the keyboard takes the bottom). Elsewhere: beside it.
    private var alignment: Alignment {
        guard compact else { return .leading }
        return step == .connect ? .top : .bottom
    }

    @ViewBuilder
    private var page: some View {
        switch step {
        case .welcome:
            OnboardingWelcome(start: { connecting = true }, openSettings: openSettings).transition(pageTransition)
        case .connect:
            OnboardingConnect(text: $pasted, back: { connecting = false }).transition(pageTransition)
        case .progress:
            OnboardingProgress(edit: { connecting = true }).transition(pageTransition)
        }
    }

    private var pageTransition: AnyTransition {
        .asymmetric(insertion: .opacity.combined(with: .offset(y: 24)), removal: .opacity)
    }

    private func backdrop(_ size: CGSize) -> some View {
        OnboardingArtworkWall(posters: posters, tileWidth: compact ? 124 : 168)
            .opacity(step == .connect && compact ? 0.3 : 1)
            .overlay {
                if compact {
                    LinearGradient(stops: [.init(color: .black.opacity(0.35), location: 0), .init(color: .clear, location: 0.2),
                                           .init(color: .black.opacity(0.75), location: 0.5), .init(color: .black, location: 0.66)],
                                   startPoint: .top, endPoint: .bottom)
                } else {
                    LinearGradient(stops: [.init(color: .black, location: 0), .init(color: .black.opacity(0.94), location: min(0.6, 420 / max(size.width, 1))),
                                           .init(color: .black.opacity(0.1), location: 0.85)],
                                   startPoint: .leading, endPoint: .trailing)
                }
            }
            .ignoresSafeArea()
    }

    private func loadPosters() async {
        guard model.onboardingSourceId != nil else { return }
        let movies = ((try? await model.db.movies(sort: .added, limit: 30)) ?? []).compactMap { $0.posterURL?.nilIfEmpty }
        let shows = ((try? await model.db.series(sort: .added, limit: 30)) ?? []).compactMap { $0.coverURL?.nilIfEmpty }
        let all = Array((movies + shows).shuffled())
        guard !Task.isCancelled, posters.isEmpty, all.count >= 6 else { return }
        posters = all
    }
}

// MARK: - Welcome

private struct OnboardingWelcome: View {
    @Environment(\.tunerCompact) private var compact
    let start: () -> Void
    let openSettings: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            OnboardingMark().padding(.bottom, 22)
            Text("All your TV,\nin one place.")
                .font(.tunerDisplay(compact ? 34 : 46))
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .padding(.bottom, 12)
            Text("Bring the playlist from your provider. \(Distribution.appName) turns it into live channels, movies and shows.")
                .font(.title3)
                .foregroundStyle(.white.opacity(0.72))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.bottom, 30)
            Button("Get Started", action: start)
                .buttonStyle(OnboardingButtonStyle())
                .keyboardShortcut(.defaultAction)
                .padding(.bottom, 10)
            Button("Sync from another device", action: openSettings)
                .buttonStyle(OnboardingButtonStyle(prominent: false))
                .padding(.bottom, 22)
            Text("\(Distribution.appName) is a player. It doesn't include any channels or content.")
                .font(.footnote)
                .foregroundStyle(.white.opacity(0.55))
                .frame(maxWidth: .infinity, alignment: compact ? .center : .leading)
                .multilineTextAlignment(compact ? .center : .leading)
        }
        .foregroundStyle(.white)
    }
}

/// The app icon's glyph.
private struct OnboardingMark: View {
    var body: some View {
        RoundedRectangle(cornerRadius: 14, style: .continuous)
            .fill(LinearGradient(colors: [Color(red: 0, green: 0.66, blue: 0.9), Color(red: 0.04, green: 0.17, blue: 0.4)],
                                 startPoint: .topTrailing, endPoint: .bottomLeading))
            .frame(width: 56, height: 56)
            .overlay { Image(systemName: "play.tv").font(.system(size: 25, weight: .semibold)).foregroundStyle(.white) }
            .accessibilityHidden(true)
    }
}

// MARK: - Connect

private struct OnboardingConnect: View {
    @Environment(AppModel.self) private var model
    @Environment(\.tunerCompact) private var compact
    @Binding var text: String
    let back: () -> Void

    /// What the message didn't say, typed below it.
    @ViewState private var username = ""
    @ViewState private var password = ""
    @ViewState private var mac = ""
    @ViewState private var checking: Task<Void, Never>?
    @ViewState private var error: String?
    @FocusState private var editing: Bool

    private var found: ProviderInput? { ProviderInput.parse(text) }

    /// `found` with the typed-in parts.
    private var completed: ProviderInput? {
        guard var input = found else { return nil }
        for field in input.missing {
            switch field {
            case .username: input.username = username.trimmingCharacters(in: .whitespaces).nilIfEmpty
            case .password: input.password = password.nilIfEmpty
            case .mac:
                let typed = mac.trimmingCharacters(in: .whitespaces).uppercased().replacingOccurrences(of: "-", with: ":")
                input.mac = typed.wholeMatch(of: #/([0-9A-F]{2}:){5}[0-9A-F]{2}/#) != nil ? typed : nil
            }
        }
        return input
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button(action: back) {
                Image(systemName: "chevron.backward")
            }
            .buttonStyle(GlassButtonStyle(circle: true))
            .accessibilityLabel("Back")
            .padding(.bottom, 24)

            Text("Connect your provider")
                .font(.tunerDisplay(compact ? 27 : 34))
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .padding(.bottom, 10)
            Text("Paste the link, or the whole message they sent you.")
                .font(.title3)
                .foregroundStyle(.white.opacity(0.72))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.bottom, 22)

            field.padding(.bottom, 12)

            if let found {
                foundCard(found).transition(.opacity.combined(with: .offset(y: 8)))
            } else if !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Text("No link or server address here yet.")
                    .font(.callout)
                    .foregroundStyle(.white.opacity(0.6))
            }

            if let error {
                Label(error, systemImage: "exclamationmark.triangle.fill")
                    .font(.callout)
                    .foregroundStyle(.orange)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 12)
            }

            Button(action: connect) {
                HStack(spacing: 10) {
                    if checking != nil { ProgressView().controlSize(.small).tint(.black).environment(\.colorScheme, .light) }
                    Text(checking == nil ? "Connect" : "Connecting…")
                }
            }
            .buttonStyle(OnboardingButtonStyle())
            .keyboardShortcut(.defaultAction)
            .disabled(completed?.isComplete != true || checking != nil)
            .padding(.top, 22)
            .padding(.bottom, 10)

            otherWays
        }
        .foregroundStyle(.white)
        .animation(.smooth(duration: 0.3), value: found)
        .onChange(of: text) { error = nil }
        .onDisappear { checking?.cancel() }
    }

    private var field: some View {
        TextField("Link or message", text: $text, prompt: Text(verbatim: "http://…").foregroundStyle(.white.opacity(0.4)), axis: .vertical)
            .textFieldStyle(.plain)
            .labelsHidden()
            .lineLimit(3...7)
            .font(.system(.body, design: .monospaced))
            .autocorrectionDisabled()
            #if os(iOS)
            .textInputAutocapitalization(.never)
            .keyboardType(.URL)
            #endif
            .focused($editing)
            .padding(16)
            .padding(.trailing, text.isEmpty ? 96 : 28)
            .background(.white.opacity(0.1), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(.white.opacity(editing ? 0.45 : 0.14)))
            .contentShape(Rectangle())
            .onTapGesture { editing = true }
            .overlay(alignment: .topTrailing) {
                if text.isEmpty {
                    // The system's paste button: no "allow paste?" question.
                    PasteButton(payloadType: String.self) { strings in
                        Task { @MainActor in
                            text = strings.joined(separator: "\n")
                            editing = false
                        }
                    }
                    .buttonBorderShape(.capsule)
                    .padding(12)
                } else {
                    Button { text = "" } label: {
                        Image(systemName: "xmark.circle.fill").foregroundStyle(.white.opacity(0.5))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Clear")
                    .padding(16)
                }
            }
    }

    private func foundCard(_ input: ProviderInput) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                SettingsSourceIcon(kind: input.kind, size: 38)
                VStack(alignment: .leading, spacing: 2) {
                    Text(Self.title(input.kind)).font(.headline)
                    Text(input.host).font(.callout).foregroundStyle(.white.opacity(0.65)).lineLimit(1).truncationMode(.middle)
                }
                Spacer(minLength: 0)
                if input.isComplete {
                    Image(systemName: "checkmark.circle.fill").font(.title2).foregroundStyle(.green)
                        .accessibilityLabel("Ready to connect")
                }
            }
            if !input.isComplete {
                ForEach(input.missing, id: \.self) { missingField($0) }
            }
        }
        .padding(14)
        .background(.white.opacity(0.1), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    @ViewBuilder
    private func missingField(_ field: ProviderInput.Field) -> some View {
        Group {
            switch field {
            case .username: TextField("Username", text: $username)
            case .password: SecureField("Password", text: $password)
            case .mac: TextField("MAC address (00:1A:79:…)", text: $mac)
            }
        }
        .textFieldStyle(.plain)
        .autocorrectionDisabled()
        #if os(iOS)
        .textInputAutocapitalization(field == .mac ? .characters : .never)
        #endif
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .background(.black.opacity(0.35), in: RoundedRectangle(cornerRadius: 11, style: .continuous))
    }

    private static func title(_ kind: Source.Kind) -> String {
        switch kind {
        case .m3u: "Playlist link"
        case .xtream: "Provider account"
        case .stalker: "Set-top box portal"
        }
    }

    private var otherWays: some View {
        Menu {
            Button("Choose an M3U File…", systemImage: "doc", action: openFile)
            Section("Enter details yourself") {
                ForEach(Source.Kind.allCases, id: \.self) { kind in
                    Button(kind.displayName) { model.sourceEditor = SourceEditorRequest(source: nil, kind: kind) }
                }
            }
        } label: {
            Text("Other ways to connect")
                .font(.callout.weight(.medium))
                .foregroundStyle(.white.opacity(0.8))
                .frame(maxWidth: .infinity, minHeight: 44)
                .contentShape(Rectangle())
        }
        .menuStyle(.button)
        .buttonStyle(.plain)
        .menuIndicator(.hidden)
    }

    /// Accounts and portals answer a login check at once, so a wrong password shows here. A playlist link has no such
    /// check short of downloading it, which the next screen does anyway.
    private func connect() {
        guard let input = completed, input.isComplete, checking == nil else { return }
        editing = false
        error = nil
        let source = input.source()
        guard source.kind != .m3u else { return model.addSource(source) }
        checking = Task {
            defer { checking = nil }
            do {
                _ = try await model.testSource(source)
                guard !Task.isCancelled else { return }
                model.addSource(source)
            } catch {
                guard !Task.isCancelled else { return }
                self.error = error.localizedDescription
            }
        }
    }

    private func openFile() {
        let panel = NSOpenPanel()
        panel.canChooseFiles = true
        panel.canChooseDirectories = false
        panel.allowsMultipleSelection = false
        panel.prompt = "Add Playlist"
        panel.message = "Choose an M3U playlist file."
        panel.allowedContentTypes = [UTType.m3uPlaylist, UTType(filenameExtension: "m3u8"), UTType.plainText].compactMap { $0 }
        let handler: (NSApplication.ModalResponse) -> Void = { response in
            guard response == .OK, let picked = panel.url else { return }
            let url = Distribution.playlistFileURL(for: picked)
            model.addSource(Source(name: picked.deletingPathExtension().lastPathComponent, kind: .m3u, url: url.absoluteString))
        }
        if let window = model.mainWindow ?? NSApp.keyWindow {
            panel.beginSheetModal(for: window, completionHandler: handler)
        } else {
            panel.begin(completionHandler: handler)
        }
    }
}

// MARK: - Progress

private struct OnboardingProgress: View {
    @Environment(AppModel.self) private var model
    @Environment(\.tunerCompact) private var compact
    /// Back to the connection details, after the playlist was removed.
    let edit: () -> Void

    private var source: Source? { model.sources.first { $0.id == model.onboardingSourceId } }
    private var phase: SyncEvent.Phase? { model.onboardingSourceId.flatMap { model.activeSyncs[$0]?.phase } }
    private var isFinished: Bool { phase == nil && (source?.lastSyncedAt != nil || source?.lastError != nil) }
    private var titles: Int { (source?.movieCount ?? 0) + (source?.seriesCount ?? 0) }
    private var isEmpty: Bool { (source?.channelCount ?? 0) + titles == 0 }
    private var hasFailed: Bool { isFinished && isEmpty }
    /// The guide can take minutes and nothing waits for it.
    private var canStart: Bool { !isEmpty && (isFinished || phase == .guide) }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(hasFailed ? "That didn't work" : canStart ? "Ready to watch" : "Building your library")
                .font(.tunerDisplay(compact ? 28 : 36))
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .contentTransition(.opacity)
                .padding(.bottom, 22)

            if hasFailed {
                Text(source?.lastError ?? "The playlist is empty. Check the link with your provider.")
                    .font(.title3)
                    .foregroundStyle(.white.opacity(0.72))
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.bottom, 26)
                Button("Edit Details") {
                    edit()
                    model.cancelOnboardingSource()
                }
                .buttonStyle(OnboardingButtonStyle())
                .padding(.bottom, 10)
                Button("Try Again") { if let source { model.sync(source.id) } }
                    .buttonStyle(OnboardingButtonStyle(prominent: false))
            } else {
                VStack(spacing: 18) {
                    row("Live channels", symbol: "dot.radiowaves.left.and.right", count: source?.channelCount, state: state(of: .channels))
                    // An M3U playlist arrives in one piece: no separate step, but it may hold movies.
                    if source?.kind != .m3u || titles > 0 {
                        row("Movies and shows", symbol: "film", count: titles, state: state(of: source?.kind == .m3u ? .channels : .vod))
                    }
                    row("TV guide", symbol: "calendar", count: nil, state: state(of: .guide))
                }
                .padding(.bottom, 30)
                Button("Start Watching") { withAnimation(.smooth(duration: 0.5)) { model.finishOnboarding() } }
                    .buttonStyle(OnboardingButtonStyle())
                    .keyboardShortcut(.defaultAction)
                    .disabled(!canStart)
                    .padding(.bottom, 12)
                Text(canStart && !isFinished ? "The guide keeps loading in the background." : " ")
                    .font(.footnote)
                    .foregroundStyle(.white.opacity(0.55))
                    .frame(maxWidth: .infinity, alignment: compact ? .center : .leading)
            }
        }
        .foregroundStyle(.white)
        .animation(.smooth(duration: 0.4), value: canStart)
        .animation(.smooth(duration: 0.4), value: phase)
        .sensoryFeedback(.success, trigger: canStart) { _, ready in ready }
    }

    private enum RowState { case waiting, running, done }

    private func state(of step: SyncEvent.Phase) -> RowState {
        let order: [SyncEvent.Phase] = [.started, .channels, .vod, .guide]
        if isFinished { return .done }
        guard let phase, let now = order.firstIndex(of: phase), let mine = order.firstIndex(of: step) else { return .waiting }
        return now > mine ? .done : now == mine ? .running : .waiting
    }

    private func row(_ title: String, symbol: String, count: Int?, state: RowState) -> some View {
        HStack(spacing: 14) {
            Image(systemName: symbol)
                .font(.system(size: 17, weight: .semibold))
                .frame(width: 42, height: 42)
                .background(.white.opacity(0.12), in: Circle())
            Text(title).font(.title3.weight(.medium))
            Spacer(minLength: 8)
            switch state {
            case .waiting: EmptyView()
            case .running: ProgressView().controlSize(.small)
            case .done:
                if let count {
                    Text(count.formatted()).font(.title3.weight(.bold)).monospacedDigit().contentTransition(.numericText())
                } else {
                    Image(systemName: "checkmark").font(.body.weight(.bold)).foregroundStyle(.green)
                }
            }
        }
        .opacity(state == .waiting ? 0.45 : 1)
        .accessibilityElement(children: .combine)
        .accessibilityValue(state == .waiting ? "Waiting" : state == .running ? "Loading" : "Done")
    }
}

/// Onboarding's full-width capsule: white for the main action, translucent for the other.
private struct OnboardingButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled
    var prominent = true

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 17, weight: .semibold))
            .frame(maxWidth: .infinity, minHeight: 52)
            .foregroundStyle(prominent ? .black : .white)
            .background(Capsule().fill(.white.opacity(prominent ? 1 : 0.14)))
            .opacity(isEnabled ? (configuration.isPressed ? 0.75 : 1) : 0.4)
            .contentShape(Capsule())
    }
}
