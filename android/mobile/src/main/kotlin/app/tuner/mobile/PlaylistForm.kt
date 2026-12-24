package app.tuner.mobile

import app.tuner.core.models.Source
import app.tuner.core.providers.XtreamURLs

/**
 * What the playlist editor holds while it's open (ONB-3…ONB-5): its fields as typed, and the rules that turn them into a
 * `Source`. Kept apart from the screen so the rules can be tested.
 */
data class PlaylistForm(
    val kind: Source.Kind,
    val name: String = "",
    val url: String = "",
    val username: String = "",
    /** Empty while editing means "keep the saved one": the editor never shows a stored password. */
    val password: String = "",
    val mac: String = "",
    val includeLive: Boolean = true,
    val includeVOD: Boolean = true,
    val autoLoadEPG: Boolean = true,
    val epgURL: String = "",
    val userAgent: String = "",
    val backupURLs: String = "",
) {
    /** An Xtream account hidden in a pasted M3U link (get.php), offered as "Use Xtream Codes" so VOD and catch-up work. */
    val offersXtream: Boolean get() = kind == Source.Kind.M3U && XtreamURLs.parseCredentials(url) != null

    /**
     * The address field changed. An Xtream link or labelled credential block pasted into the field fills in the whole
     * account at once; a link typed by hand waits for `finished()`, since it already reads as a link at the first
     * letter of its password. Line breaks are stripped so multi-line text can never hide below the single-line input.
     */
    fun withURL(text: String): PlaylistForm {
        if (kind == Source.Kind.XTREAM && looksLikePaste(url, text)) asXtream(text)?.let { return it }
        return copy(url = text.replace(NEWLINES, ""))
    }

    /**
     * The username field changed. A pasted Xtream link or labelled credential block fills in all three fields; any
     * other line breaks become spaces so accidental multi-line pastes are visibly exposed on one line.
     */
    fun withUsername(text: String): PlaylistForm {
        if (kind == Source.Kind.XTREAM && looksLikePaste(username, text)) asXtream(text)?.let { return it }
        return copy(username = text.replace(NEWLINES, " "))
    }

    /**
     * The password field changed. A pasted Xtream link or labelled credential block fills in all three fields; any
     * other line breaks are stripped while keeping internal spaces intact.
     */
    fun withPassword(text: String): PlaylistForm {
        if (kind == Source.Kind.XTREAM && looksLikePaste(password, text)) asXtream(text)?.let { return it }
        return copy(password = text.replace(NEWLINES, ""))
    }

    /** Done typing (testing or saving): an Xtream link still in the address field becomes the account it names. */
    fun finished(): PlaylistForm = if (kind == Source.Kind.XTREAM) asXtream(url) ?: this else this

    /** The same link as an Xtream account. */
    fun usingXtream(): PlaylistForm = asXtream(url) ?: this

    private fun asXtream(text: String): PlaylistForm? = parsePastedBlock(text)?.let { (base, user, pass) ->
        copy(kind = Source.Kind.XTREAM, url = base, username = user, password = pass)
    }

    /** What's missing or wrong, or null when it can be saved. `saved` is the playlist being edited. */
    fun problem(saved: Source? = null): String? = when {
        url.isBlank() -> when (kind) {
            Source.Kind.M3U -> "Enter the playlist's address."
            Source.Kind.XTREAM -> "Enter the server's address."
            Source.Kind.STALKER -> "Enter the portal's address."
        }
        !url.trim().startsWith("file://") && url.trim().any { it.isWhitespace() } -> "Enter a valid web address."
        kind == Source.Kind.XTREAM && (username.contains('\n') || username.contains('\r')) -> "Username can't contain multiple lines."
        kind == Source.Kind.XTREAM && username.isBlank() -> "Enter your username."
        kind == Source.Kind.XTREAM && password.isEmpty() && saved?.password == null -> "Enter your password."
        kind == Source.Kind.STALKER && !MAC.matches(mac.trim()) -> "Enter the MAC address as six pairs, like 00:1A:79:12:AB:CD."
        else -> null
    }

    /** The playlist to save: a new one, or `saved` with the edits (its id, order and sync status stay as they are). */
    fun toSource(saved: Source? = null): Source {
        val address = withScheme(url.replace(NEWLINES, "").trim())
        val base = saved ?: Source(name = "", kind = kind, url = address)
        return base.copy(
            kind = kind,
            name = name.replace(NEWLINES, " ").trim().ifEmpty { kind.displayName },
            url = address,
            username = username.replace(NEWLINES, " ").trim().ifEmpty { null },
            password = password.replace(NEWLINES, "").ifEmpty { saved?.password },
            mac = mac.replace(NEWLINES, "").trim().uppercase().ifEmpty { null },
            includeLive = includeLive,
            includeVOD = includeVOD,
            autoLoadEPG = autoLoadEPG,
            epgURL = epgURL.replace(NEWLINES, "").trim().ifEmpty { null }?.let(::withScheme),
            userAgent = userAgent.replace(NEWLINES, " ").trim().ifEmpty { null },
            backupURLs = backupURLs.lines().map { it.trim() }.filter { it.isNotEmpty() }.map(::withScheme),
            needsPassword = base.needsPassword && password.replace(NEWLINES, "").isEmpty(),
            lastError = null,
        )
    }

    companion object {
        private val MAC = Regex("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}")
        private val NEWLINES = Regex("[\\r\\n]+")
        private val SERVER_KEYS = setOf("server", "url", "host", "portal", "server url", "host url")
        private val USER_KEYS = setOf("username", "user", "login")
        private val PASS_KEYS = setOf("password", "pass", "pwd")

        fun of(source: Source) = PlaylistForm(
            kind = source.kind, name = source.name, url = source.url.replace(NEWLINES, ""), username = source.username.orEmpty().replace(NEWLINES, " "), mac = source.mac.orEmpty(),
            includeLive = source.includeLive, includeVOD = source.includeVOD, autoLoadEPG = source.autoLoadEPG,
            epgURL = source.epgURL.orEmpty(), userAgent = source.userAgent.orEmpty(), backupURLs = source.backupURLs.joinToString("\n"),
        )

        /** Providers' addresses are often passed around without the scheme. */
        private fun withScheme(address: String) = if ("://" in address) address else "http://$address"

        /**
         * True when a whole link or credential block appears to have been pasted (at least 12 newly inserted characters),
         * rather than typed one letter or short Android IME chunk at a time or deleted with backspace.
         */
        private fun looksLikePaste(old: String, new: String): Boolean {
            if (old == new) return false
            var prefix = 0
            while (prefix < old.length && prefix < new.length && old[prefix] == new[prefix]) prefix++
            var suffix = 0
            while (suffix < old.length - prefix && suffix < new.length - prefix &&
                old[old.lastIndex - suffix] == new[new.lastIndex - suffix]
            ) suffix++
            return new.length - prefix - suffix >= 12
        }

        /** Parses a pasted Xtream link, a link surrounded by text, or a multi-line labelled credential block. */
        private fun parsePastedBlock(text: String): Triple<String, String, String>? {
            XtreamURLs.parseCredentials(text)?.let { return it }
            text.split(Regex("\\s+")).forEach { token ->
                if (token.startsWith("http://", ignoreCase = true) || token.startsWith("https://", ignoreCase = true)) {
                    XtreamURLs.parseCredentials(token)?.let { return it }
                }
            }
            if ('\n' !in text && '\r' !in text) return null
            var server: String? = null
            var user: String? = null
            var pass: String? = null
            for (rawLine in text.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                val sep = line.indexOfFirst { it == ':' || it == '=' }
                if (sep <= 0) continue
                val key = line.substring(0, sep).trim().lowercase()
                val value = line.substring(sep + 1).trim()
                if (value.isEmpty()) continue
                when (key) {
                    in SERVER_KEYS -> if (server == null) server = value
                    in USER_KEYS -> if (user == null) user = value
                    in PASS_KEYS -> if (pass == null) pass = value
                }
            }
            return if (server != null && user != null && pass != null) Triple(withScheme(server), user, pass) else null
        }
    }
}
