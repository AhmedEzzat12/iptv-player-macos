package app.tuner.tv.ui.settings

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.tv.material3.Text
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.Channel
import app.tuner.core.models.Source
import app.tuner.core.providers.XtreamURLs
import app.tuner.core.skip.SkipMode
import app.tuner.tv.app
import app.tuner.tv.designsystem.MarqueeButton
import app.tuner.tv.designsystem.MarqueeDarkColors
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeFieldBox
import app.tuner.tv.designsystem.MarqueeListRow
import app.tuner.tv.designsystem.MarqueeNotice
import app.tuner.tv.designsystem.MarqueePageTitle
import app.tuner.tv.designsystem.MarqueePanel
import app.tuner.tv.designsystem.MarqueeShapes
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeSurface
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.fieldText
import app.tuner.tv.designsystem.marqueeControlColors
import app.tuner.tv.share.PlaylistShareServer
import app.tuner.tv.ui.ConfirmDialog
import app.tuner.tv.ui.FocusBleed
import app.tuner.tv.ui.bleedStart
import app.tuner.tv.ui.focusWhenReady
import app.tuner.tv.ui.initialFocus
import app.tuner.tv.ui.rememberedFocus
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Settings' panes, in the order of the list on the left. */
private enum class SettingsPane(val title: String) { PLAYLISTS("Playlists"), PLAYBACK("Playback"), GUIDE("Guide & library"), HIDDEN("Hidden"), ABOUT("About") }

/**
 * Settings, as on the Apple TV: the panes in a list on the left, the chosen pane on the right (Appendix D → Settings).
 * Moving through the list shows each pane; Right goes into it, Left or Back comes back.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PlaylistsScreen(onAdd: () -> Unit, onEdit: (String) -> Unit) {
    val app = LocalContext.current.app
    val prefs = app.prefs
    val scope = rememberCoroutineScope()
    var sources by remember { mutableStateOf<List<Source>>(emptyList()) }
    val progress by app.sync.progress.collectAsState()
    var revision by remember { mutableStateOf(0) }
    var pendingRemove by remember { mutableStateOf<Source?>(null) }
    var hiddenChannels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var hiddenCategories by remember { mutableStateOf<List<Triple<String, String, CategoryKind>>>(emptyList()) }
    var pane by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(SettingsPane.PLAYLISTS) }
    LaunchedEffect(revision, progress?.done) { sources = app.library.sources() }
    LaunchedEffect(Unit) { app.database.changes.collect { revision++ } }
    LaunchedEffect(revision) {
        hiddenChannels = app.library.hiddenChannels()
        hiddenCategories = app.library.hiddenCategories()
    }
    val paneFocus = remember { SettingsPane.entries.associateWith { androidx.compose.ui.focus.FocusRequester() } }
    var contentHasFocus by remember { mutableStateOf(false) }
    BackHandler(enabled = contentHasFocus) { runCatching { paneFocus.getValue(pane).requestFocus() } }
    val c = MarqueeTheme.colors

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space8)) {
        Column(Modifier.width(MarqueeSizes.sideList).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
            MarqueePageTitle("Settings")
            // Entering the list lands on the open pane, not on whichever row is level with the focused setting.
            Column(Modifier.focusProperties { enter = { paneFocus.getValue(pane) } }.focusGroup(), verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1)) {
                SettingsPane.entries.forEach { p ->
                    MarqueeListRow(p.title, onClick = { pane = p },
                        modifier = Modifier.focusRequester(paneFocus.getValue(p)).initialFocus(enabled = p == SettingsPane.PLAYLISTS)
                            .onFocusChanged { if (it.isFocused) pane = p },
                        selected = p == pane)
                }
            }
        }
        LazyColumn(
            Modifier.width(MarqueeSizes.listWidth).fillMaxHeight().bleedStart().onFocusChanged { contentHasFocus = it.hasFocus },
            verticalArrangement = Arrangement.spacedBy(if (pane == SettingsPane.PLAYLISTS) MarqueeDimens.space4 else MarqueeDimens.space1),
            contentPadding = PaddingValues(start = FocusBleed, top = MarqueeDimens.space12, bottom = MarqueeDimens.space12, end = MarqueeDimens.space2),
        ) {
            when (pane) {
                SettingsPane.PLAYLISTS -> {
                    item { MarqueeButton("Add playlist", icon = Icons.Rounded.Add, onClick = onAdd, modifier = Modifier.rememberedFocus("settings/add")) }
                    if (sources.isEmpty()) item { PaneNote("No playlists yet. Add one from your phone, or type it in.") }
                    items(sources, key = { it.id }) { s ->
                        MarqueePanel(Modifier.fillMaxWidth()) {
                            Text("${s.kind.displayName} · ${host(s.url)}".uppercase(), style = MarqueeTheme.type.overline, color = c.inkMuted)
                            Text(s.name, style = MarqueeTheme.type.title3)
                            val counts = "${s.channelCount} channels · ${s.movieCount} movies · ${s.seriesCount} shows"
                            val synced = s.lastSyncedAt?.let { " · updated " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it.toEpochMilli())) } ?: ""
                            Text(counts + synced, color = c.inkMuted, style = MarqueeTheme.type.body)
                            s.expiresAt?.let { Text("Expires " + DateFormat.getDateInstance().format(Date(it.toEpochMilli())), color = c.inkMuted, style = MarqueeTheme.type.body) }
                            if (progress?.sourceId == s.id && progress?.done == false) Text(progress!!.step, color = c.accent, style = MarqueeTheme.type.body)
                            if (s.needsPassword) MarqueeNotice("Password needed: add the playlist again")
                            s.lastError?.let { MarqueeNotice(it) }
                            Spacer(Modifier.height(MarqueeDimens.space2))
                            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space3)) {
                                MarqueeButton("Refresh", onClick = { scope.launch { app.sync.sync(s.id); revision++ } }) // sync runs off the main thread
                                MarqueeButton("Edit", onClick = { onEdit(s.id) }, modifier = Modifier.rememberedFocus("settings/edit/${s.id}"))
                                MarqueeButton("Remove", onClick = { pendingRemove = s })
                            }
                        }
                    }
                }
                SettingsPane.PLAYBACK -> {
                    item {
                        MarqueeListRow("Live stream format",
                            onClick = { prefs.liveFormat = if (prefs.liveFormat == "hls") "ts" else "hls" },
                            detail = "Xtream live channels. Try HLS if channels stutter or won't start.",
                            value = if (prefs.liveFormat == "hls") "HLS" else "Automatic")
                    }
                    item {
                        MarqueeListRow("Automatic failover",
                            onClick = { prefs.autoFailover = !prefs.autoFailover },
                            detail = "When a live stream stops, try the channel in your other playlists.",
                            checked = prefs.autoFailover)
                    }
                    item {
                        MarqueeListRow("Resume where you left off",
                            onClick = { prefs.resumePlayback = !prefs.resumePlayback },
                            checked = prefs.resumePlayback)
                    }
                    item {
                        MarqueeListRow("Play next episode automatically",
                            onClick = { prefs.autoplayNextEpisode = !prefs.autoplayNextEpisode },
                            checked = prefs.autoplayNextEpisode)
                    }
                    item {
                        MarqueeListRow("“Up next” countdown",
                            onClick = { prefs.upNextCountdown = cycle(listOf(0, 5, 10, 15, 20, 30), prefs.upNextCountdown) },
                            value = if (prefs.upNextCountdown == 0) "Off" else "${prefs.upNextCountdown} seconds")
                    }
                    item {
                        MarqueeListRow("Skip intro and credits",
                            onClick = { prefs.skipSegmentsRaw = cycle(SkipMode.entries.map { it.raw }, prefs.skipSegmentsRaw) },
                            detail = "Timings come from public intro databases, when they know the title.",
                            value = when (prefs.skipSegments) {
                                SkipMode.BUTTON -> "Show a button"; SkipMode.AUTOMATIC -> "Skip automatically"; SkipMode.OFF -> "Off"
                            })
                    }
                }
                SettingsPane.GUIDE -> {
                    item {
                        MarqueeListRow("Refresh channels and guide",
                            onClick = { prefs.liveRefreshHours = cycle(listOf(0, 3, 6, 12, 24), prefs.liveRefreshHours) },
                            detail = "Checked when the app starts.",
                            value = refreshTitle(prefs.liveRefreshHours))
                    }
                    item {
                        MarqueeListRow("Refresh movies and shows",
                            onClick = { prefs.vodRefreshHours = cycle(listOf(0, 12, 24, 48, 168), prefs.vodRefreshHours) },
                            value = refreshTitle(prefs.vodRefreshHours))
                    }
                }
                SettingsPane.HIDDEN -> {
                    if (hiddenChannels.isEmpty() && hiddenCategories.isEmpty()) {
                        item { PaneNote("Nothing is hidden. Hold OK on a channel or category to hide it.") }
                    }
                    items(hiddenCategories, key = { "cat" + it.first }) { (id, name, kind) ->
                        val where = when (kind) { CategoryKind.LIVE -> "Live TV category"; CategoryKind.MOVIE -> "Movies category"; else -> "TV shows category" }
                        MarqueeListRow(name, onClick = { scope.launch { app.library.setCategoryHidden(id, false) } }, detail = where, value = "Show")
                    }
                    items(hiddenChannels, key = { "ch" + it.id }) { ch ->
                        MarqueeListRow(ch.displayName, onClick = { scope.launch { app.library.setChannelHidden(ch.id, false) } }, detail = "Channel", value = "Show")
                    }
                }
                SettingsPane.ABOUT -> {
                    item {
                        val context = LocalContext.current
                        val info = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull() }
                        MarqueePanel(Modifier.fillMaxWidth()) {
                            Text("Antenna", style = MarqueeTheme.type.title2)
                            Text("Version ${info?.versionName ?: "?"} (${info?.longVersionCode ?: 0})", color = c.inkMuted, style = MarqueeTheme.type.body)
                            Spacer(Modifier.height(MarqueeDimens.space2))
                            Text("You're responsible for the playlists you add. Antenna doesn't provide any channels or content.",
                                color = c.inkMuted, style = MarqueeTheme.type.body)
                        }
                    }
                }
            }
        }
    }

    pendingRemove?.let { s ->
        ConfirmDialog("Remove “${s.name}”?", "Its channels, movies, shows and guide are removed from Antenna. You can add it again at any time.",
            "Remove playlist", onConfirm = { scope.launch { app.library.deleteSource(s.id); revision++ } }) { pendingRemove = null }
    }
}

@Composable
private fun PaneNote(text: String) {
    Text(text, style = MarqueeTheme.type.body, color = MarqueeTheme.colors.inkMuted, modifier = Modifier.padding(vertical = MarqueeDimens.space2))
}

private fun <T> cycle(values: List<T>, current: T): T = values[(values.indexOf(current) + 1).mod(values.size)]
private fun refreshTitle(hours: Int) = when {
    hours == 0 -> "Manually"
    hours % 24 == 0 && hours >= 24 -> if (hours == 24) "Every day" else if (hours == 168) "Every week" else "Every ${hours / 24} days"
    else -> "Every $hours hours"
}

private fun host(url: String) = runCatching { java.net.URI(url.trim()).host }.getOrNull() ?: "local file"

/**
 * Add a playlist: a QR code for the phone (camera page or Antenna's Send to TV) next to "Type it in".
 * What arrives is shown for confirmation (name, type, host; never the password), then tested, saved and synced.
 */
@Composable
fun AddPlaylistScreen(onDone: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val c = MarqueeTheme.colors
    var received by remember { mutableStateOf<Source?>(null) }
    var typing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusError by remember { mutableStateOf(false) }
    val server = remember { PlaylistShareServer(app.scope) { received = it } }
    var url by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        url = server.start()
        onDispose { server.stop() }
    }
    BackHandler(enabled = typing && received == null) {
        typing = false; status = null; statusError = false
    }

    fun add(source: Source) {
        scope.launch {
            statusError = false
            status = "Checking the playlist…"
            val error = app.sync.test(source)
            if (error != null) {
                statusError = true
                status = error
                return@launch
            }
            app.library.save(source)
            status = "Added. Loading channels…"
            app.scope.launch { app.sync.sync(source.id) }
            onDone()
        }
    }

    val pending = received
    when {
        pending != null -> Column(verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
            MarqueePageTitle("Add this playlist?")
            Column(verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1)) {
                Text(pending.name, style = MarqueeTheme.type.title2)
                Text("${pending.kind.displayName} · ${host(pending.url)}", color = c.inkMuted, style = MarqueeTheme.type.body)
            }
            Spacer(Modifier.height(MarqueeDimens.space2))
            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
                MarqueeButton("Add playlist", onClick = { add(pending) }, modifier = Modifier.initialFocus(pending))
                MarqueeButton("Discard", onClick = { received = null; onDone() })
            }
            status?.let {
                if (statusError) MarqueeNotice(it) else Text(it, color = c.accent, style = MarqueeTheme.type.body)
            }
        }
        typing -> TypeItIn(status, statusError) { add(it) }
        else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space12)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
                MarqueePageTitle("Add playlist")
                if (url != null) {
                    Text("Scan with your phone's camera, or use Send to TV in Antenna on your iPhone or iPad.", style = MarqueeTheme.type.title3)
                    Text("Or open $url on a phone or computer on the same Wi-Fi.", color = c.inkMuted, style = MarqueeTheme.type.body)
                    Text("Waiting for your phone…", color = c.accent, style = MarqueeTheme.type.body)
                } else {
                    Text("Connect the TV to your network to add a playlist from your phone.", style = MarqueeTheme.type.title3)
                }
                Spacer(Modifier.height(MarqueeDimens.space3))
                Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
                    MarqueeButton("Type it in", onClick = { typing = true }, modifier = Modifier.initialFocus())
                    MarqueeButton("Cancel", onClick = onDone)
                }
            }
            url?.let { link ->
                val bitmap = remember(link) { qr(link, 512) }
                // White card in both themes so phone cameras can read the QR code.
                Box(Modifier.background(MarqueeDarkColors.focusSurface, MarqueeShapes.lg).padding(MarqueeDimens.space4)) {
                    Image(bitmap.asImageBitmap(), "QR code", Modifier.size(MarqueeSizes.qrCode))
                }
            }
        }
    }
}

private fun qr(text: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size) { i -> if (matrix[i % size, i / size]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

/**
 * Edit a playlist (Apple: the source editor): name, address, account, guide address, and whether it adds live TV
 * and movies & shows. An empty password field keeps the saved password. Saving refreshes the playlist.
 */
@Composable
fun EditPlaylistScreen(id: String, onDone: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<Source?>(null) }
    LaunchedEffect(id) { source = app.library.source(id) }
    val s = source ?: return
    var name by remember(s.id) { mutableStateOf(s.name) }
    var url by remember(s.id) { mutableStateOf(s.url) }
    var username by remember(s.id) { mutableStateOf(s.username ?: "") }
    var password by remember(s.id) { mutableStateOf("") }
    var mac by remember(s.id) { mutableStateOf(s.mac ?: "") }
    var epg by remember(s.id) { mutableStateOf(s.epgURL ?: "") }
    var includeLive by remember(s.id) { mutableStateOf(s.includeLive) }
    var includeVOD by remember(s.id) { mutableStateOf(s.includeVOD) }
    var error by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier.imePadding().bleedStart(),
        verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space4),
        contentPadding = PaddingValues(start = FocusBleed, bottom = MarqueeSizes.keyboardRoom),
    ) {
        item { MarqueePageTitle("Edit playlist") }
        item { Text(s.kind.displayName, style = MarqueeTheme.type.callout, color = MarqueeTheme.colors.inkMuted) }
        item { Field("Name", name, initialFocus = true) { name = it } }
        item { Field(when (s.kind) { Source.Kind.M3U -> "Playlist URL"; Source.Kind.STALKER -> "Portal URL"; else -> "Server URL" }, url, KeyboardType.Uri) { url = it } }
        if (s.kind == Source.Kind.XTREAM) {
            item { Field("Username", username) { username = it } }
            item { Field(if (s.password != null) "Password (leave empty to keep it)" else "Password", password, secret = true) { password = it } }
        }
        if (s.kind == Source.Kind.STALKER) item { Field("MAC address", mac) { mac = it.uppercase() } }
        item { Field("Guide (XMLTV) URL, optional", epg, KeyboardType.Uri) { epg = it } }
        item {
            Column(Modifier.width(MarqueeSizes.listWidth), verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1)) {
                MarqueeListRow("Include live TV", onClick = { includeLive = !includeLive }, checked = includeLive)
                if (s.kind != Source.Kind.M3U) {
                    MarqueeListRow("Include movies and shows", onClick = { includeVOD = !includeVOD }, checked = includeVOD)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4)) {
                MarqueeButton("Save", onClick = {
                    if (url.isBlank()) { error = "Enter the playlist's address."; return@MarqueeButton }
                    scope.launch {
                        // Apply the edits to the playlist as it is now: a refresh may have updated its counts and sync
                        // times since this page opened, and those mustn't be rolled back.
                        val current = app.library.source(s.id) ?: s
                        val updated = current.copy(
                            name = name.ifBlank { s.kind.displayName }, url = url.trim(), username = username.trim().ifEmpty { null },
                            password = password.ifEmpty { current.password }, mac = mac.trim().ifEmpty { null }, epgURL = epg.trim().ifEmpty { null },
                            includeLive = includeLive, includeVOD = includeVOD,
                            needsPassword = current.needsPassword && password.isEmpty(),
                        )
                        app.library.save(updated)
                        app.scope.launch { runCatching { app.sync.sync(updated.id) } }
                        onDone()
                    }
                })
                MarqueeButton("Cancel", onClick = onDone)
            }
        }
        error?.let { item { MarqueeNotice(it) } }
    }
}

/** The on-TV form: one field per row, the on-screen keyboard for each. */
@Composable
private fun TypeItIn(status: String?, statusError: Boolean, onAdd: (Source) -> Unit) {
    var kind by remember { mutableStateOf(Source.Kind.XTREAM) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    // imePadding: the TV keyboard covers the bottom half without resizing the window, so the list makes room for it
    // and the field being edited can scroll above it (`Field` brings itself into view).
    LazyColumn(
        Modifier.imePadding().bleedStart(),
        verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space4),
        contentPadding = PaddingValues(start = FocusBleed, bottom = MarqueeSizes.keyboardRoom),
    ) {
        item { MarqueePageTitle("Add playlist") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space3)) {
                Source.Kind.entries.forEach { k ->
                    MarqueeButton(k.displayName, onClick = { kind = k }, selected = k == kind, modifier = Modifier.initialFocus(enabled = k == Source.Kind.XTREAM))
                }
            }
        }
        item { Field("Name", name) { name = it } }
        item {
            Field(when (kind) { Source.Kind.M3U -> "Playlist URL"; Source.Kind.STALKER -> "Portal URL"; else -> "Server URL, or a get.php link" }, url,
                KeyboardType.Uri) { v ->
                url = v
                // A pasted get.php / player_api.php link fills the account too.
                XtreamURLs.parseCredentials(v)?.let { (base, u, p) -> if (kind == Source.Kind.XTREAM) { url = base; username = u; password = p } }
            }
        }
        if (kind == Source.Kind.XTREAM) {
            item { Field("Username", username) { username = it } }
            item { Field("Password", password, secret = true) { password = it } }
        }
        if (kind == Source.Kind.STALKER) item { Field("MAC address", mac) { mac = it.uppercase() } }
        item {
            MarqueeButton("Add playlist", onClick = {
                if (url.isNotBlank()) onAdd(Source(name = name.ifBlank { kind.displayName }, kind = kind, url = url.trim(),
                    username = username.trim().ifEmpty { null }, password = password.ifEmpty { null }, mac = mac.trim().ifEmpty { null }))
            })
        }
        status?.let {
            item {
                if (statusError) MarqueeNotice(it) else Text(it, color = MarqueeTheme.colors.accent, style = MarqueeTheme.type.body)
            }
        }
    }
}

/**
 * A text setting for a remote: a surface showing the value until OK is pressed, then an editable field with the
 * keyboard (Done or Back ends editing). Moving through a form never pops the keyboard up on its own.
 */
@Composable
private fun Field(label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, secret: Boolean = false, initialFocus: Boolean = false, onChange: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val editor = remember { FocusRequester() }
    val button = remember { FocusRequester() }
    var returnFocus by remember { mutableStateOf(false) }
    val inView = remember { BringIntoViewRequester() }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val below = with(LocalDensity.current) { MarqueeSizes.keyboardPeek.toPx() }
    Column(Modifier.bringIntoViewRequester(inView).onSizeChanged { fieldSize = it }, verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space2)) {
        Text(label, style = MarqueeTheme.type.callout, color = MarqueeTheme.colors.inkMuted)
        if (editing) {
            var focused by remember { mutableStateOf(false) }
            MarqueeFieldBox(focused, Modifier.width(MarqueeSizes.fieldWidth)) {
                BasicTextField(
                    value, onChange, singleLine = true,
                    textStyle = fieldText(focused),
                    cursorBrush = SolidColor(fieldText(focused).color),
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { editing = false }),
                    modifier = Modifier.fillMaxWidth().focusRequester(editor)
                        .onFocusChanged { if (focused && !it.isFocused) editing = false; focused = it.isFocused }
                        .onPreviewKeyEvent { e ->
                            val down = e.type == KeyEventType.KeyDown
                            if (down && (e.key == Key.DirectionDown || e.key == Key.DirectionUp)) {
                                editing = false; true
                            } else if (e.key == Key.Back) {
                                // Reaches the field only once no keyboard is up to take it (a floating keyboard that's
                                // already hidden, or a hardware keyboard): Back then ends editing instead of doing nothing.
                                if (!down) editing = false
                                true
                            } else false
                        },
                )
            }
            LaunchedEffect(Unit) { editor.focusWhenReady() }
            // Closing the keyboard (Back) ends editing, so the D-pad moves through the form again.
            // Visibility, not height: Google TV's floating keyboard reports a zero-height inset, so testing the height
            // never saw it close and the field stayed in edit mode.
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            val imeVisible = WindowInsets.isImeVisible
            var imeWasVisible by remember { mutableStateOf(false) }
            LaunchedEffect(imeVisible) {
                if (imeVisible) {
                    imeWasVisible = true
                    // The list has just shrunk for the keyboard: scroll this field above it.
                    delay(80)
                    // The field plus a band under it as tall as the keyboard's top part: the keyboard reports less
                    // than it covers, so bringing just the field into view left it half under the suggestion bar.
                    inView.bringIntoView(Rect(0f, 0f, fieldSize.width.toFloat(), fieldSize.height + below))
                } else if (imeWasVisible) editing = false
            }
        } else {
            val shown = if (secret && value.isNotEmpty()) "•".repeat(value.length) else value
            MarqueeSurface(
                onClick = { editing = true },
                modifier = Modifier.width(MarqueeSizes.fieldWidth).height(MarqueeSizes.field).focusRequester(button).initialFocus(enabled = initialFocus),
                shape = MarqueeShapes.md,
                focusedScale = 1f,
                colors = marqueeControlColors(MarqueeTheme.colors.surface200),
            ) { focused ->
                Box(Modifier.fillMaxSize().padding(horizontal = MarqueeDimens.space6), Alignment.CenterStart) {
                    Text(shown.ifEmpty { " " }, style = fieldText(focused), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Back on the field after editing.
            LaunchedEffect(Unit) { if (returnFocus) { returnFocus = false; button.focusWhenReady() } }
        }
        LaunchedEffect(editing) { if (editing) returnFocus = true }
    }
}
