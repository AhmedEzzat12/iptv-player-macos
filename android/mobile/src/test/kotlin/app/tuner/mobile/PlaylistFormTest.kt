package app.tuner.mobile

import app.tuner.core.models.Source
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaylistFormTest {
    private val link = "http://tv.example.com:8080/get.php?username=ann&password=s3cret&type=m3u_plus"

    @Test fun pastedLinkFillsTheXtreamAccount() {
        val form = PlaylistForm(Source.Kind.XTREAM).withURL(link)
        assertEquals("http://tv.example.com:8080", form.url)
        assertEquals("ann", form.username)
        assertEquals("s3cret", form.password)
        assertNull(form.problem())
    }

    @Test fun aLinkTypedByHandIsReadWholeWhenFinished() {
        // Keyboards hand over letters in chunks as well as one by one.
        val typed = link.indices.step(3).plus(link.lastIndex).fold(PlaylistForm(Source.Kind.XTREAM)) { form, i -> form.withURL(link.take(i + 1)) }
        assertEquals(link, typed.url)
        assertEquals("s3cret", typed.finished().password)
        assertEquals("http://tv.example.com:8080", typed.finished().url)
    }

    @Test fun incompleteQueryCredentialsDoNotSplit() {
        val partial = "http://tv.example.com:8080/get.php?username=ann&password="
        val form = PlaylistForm(Source.Kind.XTREAM).withURL(partial)
        assertEquals(partial, form.url)
        assertEquals("", form.username)
        assertEquals("", form.password)
    }

    @Test fun pastedLinkInAnM3UOffersXtreamButDoesNotSwitchByItself() {
        val form = PlaylistForm(Source.Kind.M3U).withURL(link)
        assertEquals(Source.Kind.M3U, form.kind)
        assertEquals(link, form.url)
        assertTrue(form.offersXtream)
        assertEquals(Source.Kind.XTREAM, form.usingXtream().kind)
        assertFalse(PlaylistForm(Source.Kind.M3U).withURL("http://example.com/list.m3u").offersXtream)
    }

    @Test fun addressesWithoutASchemeGetHttp() {
        val source = PlaylistForm(Source.Kind.M3U, url = " example.com/list.m3u ", epgURL = "example.com/guide.xml", backupURLs = "one.example.com\n\nhttps://two.example.com").toSource()
        assertEquals("http://example.com/list.m3u", source.url)
        assertEquals("http://example.com/guide.xml", source.epgURL)
        assertEquals(listOf("http://one.example.com", "https://two.example.com"), source.backupURLs)
        assertEquals("file:///data/list.m3u", PlaylistForm(Source.Kind.M3U, url = "file:///data/list.m3u").toSource().url)
    }

    @Test fun anUnnamedPlaylistIsNamedAfterItsKind() {
        assertEquals("M3U Playlist", PlaylistForm(Source.Kind.M3U, url = "http://example.com").toSource().name)
    }

    @Test fun missingFieldsAreNamed() {
        assertNotNull(PlaylistForm(Source.Kind.M3U).problem())
        assertEquals("Enter your username.", PlaylistForm(Source.Kind.XTREAM, url = "http://example.com").problem())
        assertEquals("Enter your password.", PlaylistForm(Source.Kind.XTREAM, url = "http://example.com", username = "ann").problem())
        assertNotNull(PlaylistForm(Source.Kind.STALKER, url = "http://example.com", mac = "00:1A:79").problem())
        assertNull(PlaylistForm(Source.Kind.STALKER, url = "http://example.com", mac = "00:1a:79:12:ab:cd").problem())
    }

    @Test fun editingKeepsTheSavedPasswordAndSyncStatus() {
        val saved = Source(name = "Home", kind = Source.Kind.XTREAM, url = "http://example.com", username = "ann", password = "s3cret", channelCount = 12)
        val form = PlaylistForm.of(saved)
        assertEquals("", form.password)
        assertNull(form.problem(saved))
        val edited = form.copy(name = "Living room").toSource(saved)
        assertEquals("s3cret", edited.password)
        assertEquals(saved.id, edited.id)
        assertEquals(12, edited.channelCount)
        assertEquals("Living room", edited.name)
    }

    @Test fun enteringThePasswordClearsNeedsPassword() {
        val saved = Source(name = "Home", kind = Source.Kind.XTREAM, url = "http://example.com", username = "ann", needsPassword = true)
        assertEquals("Enter your password.", PlaylistForm.of(saved).problem(saved))
        assertFalse(PlaylistForm.of(saved).copy(password = "new").toSource(saved).needsPassword)
    }

    @Test fun pastedLabeledBlockFillsXtreamFields() {
        val block = "username: ann\npassword: s3cret\nserver: http://tv.example.com:8080"
        val fromURL = PlaylistForm(Source.Kind.XTREAM).withURL(block)
        assertEquals("http://tv.example.com:8080", fromURL.url)
        assertEquals("ann", fromURL.username)
        assertEquals("s3cret", fromURL.password)

        val fromUser = PlaylistForm(Source.Kind.XTREAM).withUsername(block)
        assertEquals("http://tv.example.com:8080", fromUser.url)
        assertEquals("ann", fromUser.username)
        assertEquals("s3cret", fromUser.password)
    }

    @Test fun pastedMultiLineUsernameDoesNotHideLines() {
        val block = "ann\n\ns3cret\n\nhttp://tv.example.com:8080"
        val form = PlaylistForm(Source.Kind.XTREAM).withUsername(block)
        assertEquals("ann s3cret http://tv.example.com:8080", form.username)
        val saved = form.copy(url = "http://tv.example.com:8080", password = "p").toSource()
        assertFalse(saved.username!!.contains('\n'))
        assertFalse(saved.username!!.contains('\r'))
    }

    @Test fun pastedPasswordStripsNewlinesOnly() {
        val form = PlaylistForm(Source.Kind.XTREAM).withPassword("s3cret \r\n")
        assertEquals("s3cret ", form.password)
    }

    @Test fun pastedLinkReplacesExistingServerUrl() {
        val existing = PlaylistForm(Source.Kind.XTREAM, url = "http://old.example.com")
        val pasted = existing.withURL(link)
        assertEquals("http://tv.example.com:8080", pasted.url)
        assertEquals("ann", pasted.username)
        assertEquals("s3cret", pasted.password)

        val typedOneByOne = link.indices.fold(PlaylistForm(Source.Kind.XTREAM)) { form, i -> form.withURL(link.take(i + 1)) }
        assertEquals(link, typedOneByOne.url)
        assertEquals("http://tv.example.com:8080", typedOneByOne.finished().url)
        assertEquals("s3cret", typedOneByOne.finished().password)
    }

    @Test fun editingClearsStaleLastErrorAndFlattensStoredNewlines() {
        val saved = Source(
            name = "Home",
            kind = Source.Kind.XTREAM,
            url = "http://example.com",
            username = "ann\n\nextra",
            password = "s3cret",
            lastError = "The server didn't answer in time.",
        )
        val form = PlaylistForm.of(saved)
        assertEquals("ann extra", form.username)
        assertNull(form.toSource(saved).lastError)
    }

    @Test fun urlWithInternalWhitespaceIsRejected() {
        assertNotNull(
            PlaylistForm(Source.Kind.XTREAM, url = "http://a.example.com extra", username = "ann", password = "p").problem(),
        )
    }
}
