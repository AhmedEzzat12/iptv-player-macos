import Foundation
import Testing
@testable import TunerCore

@Suite struct ProviderInputTests {
    @Test func readsXtreamLinks() {
        for path in ["get.php?username=u1&password=p1&type=m3u_plus&output=ts", "player_api.php?username=u1&password=p1",
                     "xmltv.php?username=u1&password=p1"] {
            let input = ProviderInput.parse("http://panel.example:8080/\(path)")
            #expect(input == ProviderInput(kind: .xtream, url: "http://panel.example:8080", username: "u1", password: "p1"))
            #expect(input?.isComplete == true)
        }
    }

    @Test func readsAPlaylistLink() {
        let input = ProviderInput.parse("  https://example.com/lists/tv.m3u8?token=abc \n")
        #expect(input == ProviderInput(kind: .m3u, url: "https://example.com/lists/tv.m3u8?token=abc"))
        #expect(input?.isComplete == true)
    }

    @Test func readsAPastedMessage() {
        let message = """
        Hello! Your account is ready.
        Server: http://panel.example:8080
        Username: Sam_42
        Password: x9:Q-z!
        Enjoy
        """
        #expect(ProviderInput.parse(message)
            == ProviderInput(kind: .xtream, url: "http://panel.example:8080", username: "Sam_42", password: "x9:Q-z!"))
    }

    @Test func readsOtherLabelsAndLayouts() {
        let expected = ProviderInput(kind: .xtream, url: "http://panel.example:8080", username: "u1", password: "p1")
        #expect(ProviderInput.parse("Host = panel.example:8080\nUser = u1\nPass = p1") == expected)
        #expect(ProviderInput.parse("Portal URL: http://panel.example:8080/ | login: u1 | pwd: p1") == expected)
        #expect(ProviderInput.parse("السيرفر: http://panel.example:8080\nاسم المستخدم: u1\nكلمة المرور: p1") == expected)
        // The label on one line, its value on the next.
        #expect(ProviderInput.parse("Server\nhttp://panel.example:8080\nUsername\nu1\nPassword\np1") == expected)
    }

    @Test func aLinkInAMessageBeatsTheLabels() {
        let message = "Username: u1\nPassword: p1\nM3U: http://panel.example/get.php?username=u1&password=p1&type=m3u_plus"
        #expect(ProviderInput.parse(message) == ProviderInput(kind: .xtream, url: "http://panel.example", username: "u1", password: "p1"))
    }

    @Test func readsAStalkerPortal() {
        let input = ProviderInput.parse("Portal: http://portal.example/c/\nMAC: 00:1a:79:12:ab:cd")
        #expect(input == ProviderInput(kind: .stalker, url: "http://portal.example/c/", mac: "00:1A:79:12:AB:CD"))
        #expect(ProviderInput.parse("http://portal.example/stalker_portal/c")?.missing == [.mac])
        // Dashes instead of colons.
        #expect(ProviderInput.parse("http://portal.example/c 00-1A-79-12-AB-CD")?.mac == "00:1A:79:12:AB:CD")
    }

    @Test func saysWhatIsMissing() {
        // A bare server is an account's address: the login is still needed.
        #expect(ProviderInput.parse("http://panel.example:8080")
            == ProviderInput(kind: .xtream, url: "http://panel.example:8080"))
        #expect(ProviderInput.parse("panel.example:8080")?.missing == [.username, .password])
        #expect(ProviderInput.parse("http://panel.example:8080\nuser: u1")?.missing == [.password])
    }

    @Test func ignoresTextWithoutAnAddress() {
        for text in ["", "   ", "hello there", "username: u1 password: p1", "ftp://example.com/list.m3u", "v1.2"] {
            #expect(ProviderInput.parse(text) == nil, "\(text)")
        }
    }

    @Test func makesASource() {
        let source = ProviderInput(kind: .xtream, url: "http://www.panel.example:8080", username: "u", password: "p").source()
        #expect(source.name == "panel.example")
        #expect(source.kind == .xtream)
        #expect(source.username == "u" && source.password == "p")
    }
}
