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
     * The address field changed. An Xtream link pasted into the empty field fills in the whole account at once; one
     * typed by hand waits for `finished()`, since it already reads as a link at the first letter of its password.
     */
    fun withURL(text: String): PlaylistForm = copy(url = text).let { if (url.isEmpty()) it.finished() else it }

    /** Done typing (testing or saving): an Xtream link still in the address field becomes the account it names. */
    fun finished(): PlaylistForm = if (kind == Source.Kind.XTREAM) asXtream(url) ?: this else this

    /** The same link as an Xtream account. */
    fun usingXtream(): PlaylistForm = asXtream(url) ?: this

    private fun asXtream(text: String): PlaylistForm? = XtreamURLs.parseCredentials(text)?.let { (base, user, pass) ->
        copy(kind = Source.Kind.XTREAM, url = base, username = user, password = pass)
    }

    /** What's missing or wrong, or null when it can be saved. `saved` is the playlist being edited. */
    fun problem(saved: Source? = null): String? = when {
        url.isBlank() -> when (kind) {
            Source.Kind.M3U -> "Enter the playlist's address."
            Source.Kind.XTREAM -> "Enter the server's address."
            Source.Kind.STALKER -> "Enter the portal's address."
        }
        kind == Source.Kind.XTREAM && username.isBlank() -> "Enter your username."
        kind == Source.Kind.XTREAM && password.isEmpty() && saved?.password == null -> "Enter your password."
        kind == Source.Kind.STALKER && !MAC.matches(mac.trim()) -> "Enter the MAC address as six pairs, like 00:1A:79:12:AB:CD."
        else -> null
    }

    /** The playlist to save: a new one, or `saved` with the edits (its id, order and sync status stay as they are). */
    fun toSource(saved: Source? = null): Source {
        val address = withScheme(url.trim())
        val base = saved ?: Source(name = "", kind = kind, url = address)
        return base.copy(
            kind = kind,
            name = name.trim().ifEmpty { kind.displayName },
            url = address,
            username = username.trim().ifEmpty { null },
            password = password.ifEmpty { saved?.password },
            mac = mac.trim().uppercase().ifEmpty { null },
            includeLive = includeLive,
            includeVOD = includeVOD,
            autoLoadEPG = autoLoadEPG,
            epgURL = epgURL.trim().ifEmpty { null }?.let(::withScheme),
            userAgent = userAgent.trim().ifEmpty { null },
            backupURLs = backupURLs.lines().map { it.trim() }.filter { it.isNotEmpty() }.map(::withScheme),
            needsPassword = base.needsPassword && password.isEmpty(),
        )
    }

    companion object {
        private val MAC = Regex("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}")

        fun of(source: Source) = PlaylistForm(
            kind = source.kind, name = source.name, url = source.url, username = source.username.orEmpty(), mac = source.mac.orEmpty(),
            includeLive = source.includeLive, includeVOD = source.includeVOD, autoLoadEPG = source.autoLoadEPG,
            epgURL = source.epgURL.orEmpty(), userAgent = source.userAgent.orEmpty(), backupURLs = source.backupURLs.joinToString("\n"),
        )

        /** Providers' addresses are often passed around without the scheme. */
        private fun withScheme(address: String) = if ("://" in address) address else "http://$address"
    }
}
