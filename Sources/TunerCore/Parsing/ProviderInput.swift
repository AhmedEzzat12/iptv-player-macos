import Foundation

/// The connection details found in whatever a provider sent: a link, a server address, or a whole message with
/// "Server: … Username: … Password: …" lines. Onboarding's one paste field runs on this, so nobody has to know whether
/// they have an "M3U", an "Xtream Codes" or a "Stalker" playlist.
public struct ProviderInput: Equatable, Sendable {
    public enum Field: Sendable { case username, password, mac }

    public var kind: Source.Kind
    /// Playlist link, or the server/portal address.
    public var url: String
    public var username: String?
    public var password: String?
    public var mac: String?

    public init(kind: Source.Kind, url: String, username: String? = nil, password: String? = nil, mac: String? = nil) {
        self.kind = kind
        self.url = url
        self.username = username
        self.password = password
        self.mac = mac
    }

    /// What the user still has to enter.
    public var missing: [Field] {
        switch kind {
        case .m3u: []
        case .xtream: (username == nil ? [.username] : []) + (password == nil ? [.password] : [])
        case .stalker: mac == nil ? [.mac] : []
        }
    }

    public var isComplete: Bool { missing.isEmpty }

    /// The server's name, for showing what was recognised (never the login).
    public var host: String {
        let host = URL(string: url)?.host ?? url
        return host.hasPrefix("www.") ? String(host.dropFirst(4)) : host
    }

    public func source() -> Source {
        Source(name: host, kind: kind, url: url, username: username, password: password, mac: mac)
    }

    /// Nil when there's no server or link in `text`.
    public static func parse(_ text: String) -> ProviderInput? {
        let links = links(in: text)
        // A link that carries the login says everything.
        for link in links {
            if let account = XtreamClient.parseCredentials(from: link), !account.username.isEmpty, !account.password.isEmpty {
                return ProviderInput(kind: .xtream, url: account.base, username: account.username, password: account.password)
            }
        }
        let labels = labelledValues(in: text)
        guard let url = links.first ?? labels[.server].flatMap(address) ?? address(text) else { return nil }
        let path = (URLComponents(string: url)?.path ?? "").lowercased()

        if let mac = mac(in: text) { return ProviderInput(kind: .stalker, url: url, mac: mac) }
        if labels[.username] == nil, labels[.password] == nil {
            if path.contains("stalker_portal") || path == "/c" || path == "/c/" { return ProviderInput(kind: .stalker, url: url) }
            // Anything with a path is a playlist; a bare server is an account's address.
            if path.count > 1 { return ProviderInput(kind: .m3u, url: url) }
        }
        return ProviderInput(kind: .xtream, url: path == "/" ? String(url.dropLast()) : url,
                             username: labels[.username], password: labels[.password])
    }

    // MARK: Pieces

    private static func links(in text: String) -> [String] {
        text.matches(of: /(?i)https?:\/\/[^\s|<>"“”]+/)
            .map { String($0.output).trimmingCharacters(in: CharacterSet(charactersIn: ",;)")) }
            .filter { URL(string: $0)?.host?.isEmpty == false }
    }

    /// A server typed without "http://": `panel.example:8080`. One word with a dotted name ending in letters, or an
    /// IP address; anything else is ordinary text.
    private static func address(_ text: String) -> String? {
        let word = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if word.lowercased().hasPrefix("http") { return URL(string: word)?.host == nil ? nil : word }
        guard word.wholeMatch(of: /(?i)([a-z0-9-]+\.)+[a-z]{2,}(:\d{2,5})?(\/\S*)?/) != nil
                || word.wholeMatch(of: /\d{1,3}(\.\d{1,3}){3}(:\d{2,5})?(\/\S*)?/) != nil else { return nil }
        return "http://" + word
    }

    private static func mac(in text: String) -> String? {
        text.firstMatch(of: /(?i)\b[0-9a-f]{2}([:-][0-9a-f]{2}){5}\b/)
            .map { String($0.output.0).uppercased().replacingOccurrences(of: "-", with: ":") }
    }

    private enum Label { case server, username, password }

    private static let names: [(Label, [String])] = [
        (.username, ["username", "user name", "user", "login", "اسم المستخدم", "المستخدم"]),
        (.password, ["password", "pass", "pwd", "كلمة المرور", "كلمة السر", "الباسورد"]),
        (.server, ["server url", "portal url", "server", "host", "portal", "dns", "url", "السيرفر", "الخادم"]),
    ]

    /// "Label: value" (or "="), one per line or separated by "|"; the value may be on the line after its label.
    private static func labelledValues(in text: String) -> [Label: String] {
        let parts = text.split(whereSeparator: { $0.isNewline || $0 == "|" })
            .map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        var found: [Label: String] = [:]
        for (index, part) in parts.enumerated() {
            guard let (label, name) = label(startingWith: part), found[label] == nil else { continue }
            let rest = part.dropFirst(name.count).trimmingCharacters(in: .whitespaces)
            if let separator = rest.first, separator == ":" || separator == "=" {
                let value = rest.dropFirst().trimmingCharacters(in: .whitespaces)
                if !value.isEmpty { found[label] = value; continue }
            } else if !rest.isEmpty {
                continue   // "Username is on the card": a sentence, not a label.
            }
            if index + 1 < parts.count, self.label(startingWith: parts[index + 1]) == nil { found[label] = parts[index + 1] }
        }
        return found
    }

    private static func label(startingWith part: String) -> (Label, String)? {
        let lower = part.lowercased()
        for (label, names) in names {
            for name in names where lower.hasPrefix(name) {
                // A whole word: "user" but not "userland".
                if let next = lower.dropFirst(name.count).first, next.isLetter || next.isNumber { continue }
                return (label, name)
            }
        }
        return nil
    }
}
