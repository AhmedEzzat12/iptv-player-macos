package app.tuner.mobile.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tuner.core.models.Source
import app.tuner.mobile.PlaylistForm
import app.tuner.mobile.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID

/** First run (ONB-1): atmospheric dark welcome with radial accent glow and clean provider cards. */
@Composable
internal fun Welcome(modifier: Modifier, onAdd: (Source.Kind) -> Unit) {
    val palette = AntennaPalette.colors
    Box(
        modifier
            .fillMaxSize()
            .background(palette.canvas)
            .background(
                Brush.radialGradient(
                    colors = listOf(palette.accent.copy(alpha = 0.22f), Color.Transparent),
                    radius = 780f,
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .padding(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = palette.accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(34.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Welcome to Antenna", style = MaterialTheme.typography.headlineLarge, color = palette.inkPrimary, textAlign = TextAlign.Center)
            Text(
                "Live TV, movies and shows from your IPTV provider, all in one place.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            WelcomeSourceCard(
                icon = Icons.Filled.CloudQueue,
                tileColor = Color(0xFF00A8CC),
                title = "Xtream Codes",
                detail = "Server, username and password",
                onClick = { onAdd(Source.Kind.XTREAM) },
            )
            WelcomeSourceCard(
                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                tileColor = Color(0xFF7C3AED),
                title = "M3U Playlist",
                detail = "A web link or an M3U file",
                onClick = { onAdd(Source.Kind.M3U) },
            )
            WelcomeSourceCard(
                icon = Icons.Filled.Router,
                tileColor = Color(0xFFEA580C),
                title = "Stalker Portal",
                detail = "Portal address and MAC address",
                onClick = { onAdd(Source.Kind.STALKER) },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Antenna doesn't provide any channels or content. You're responsible for the playlists you add.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WelcomeSourceCard(icon: ImageVector, tileColor: Color, title: String, detail: String, onClick: () -> Unit) {
    val palette = AntennaPalette.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(18.dp),
        color = palette.surface1,
        border = BorderStroke(0.75.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth().cinemaPressScale(interaction),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tileColor.copy(alpha = 0.20f),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tileColor, modifier = Modifier.size(22.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = palette.inkTertiary)
        }
    }
}

/** Settings → Playlists (SYN-4): elevated dark cards with status, counts, expiry, and actions. */
@Composable
fun PlaylistsScreen(onBack: () -> Unit, onAdd: (Source.Kind) -> Unit, onEdit: (String) -> Unit) {
    val app = LocalContext.current.app
    val palette = AntennaPalette.colors
    val sources by rememberSources()
    val progress by app.sync.progress.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Source?>(null) }

    PushedPage("Playlists", onBack, actions = {
        if (!sources.isNullOrEmpty()) {
            CinemaCircleButton(
                icon = Icons.Filled.Refresh,
                contentDescription = "Refresh all",
                onClick = {
                    val ids = sources.orEmpty().map { it.id }
                    app.scope.launch { ids.forEach { app.sync.sync(it) } }
                },
                size = 38.dp,
                tint = palette.inkPrimary,
                container = palette.surface2,
                borderColor = palette.hairline,
            )
        }
        Box {
            CinemaCircleButton(
                icon = Icons.Filled.Add,
                contentDescription = "Add playlist",
                onClick = { adding = true },
                size = 38.dp,
                tint = palette.onAccent,
                container = palette.accent,
                borderColor = Color.Transparent,
            )
            DropdownMenu(adding, onDismissRequest = { adding = false }) {
                Source.Kind.entries.forEach { kind ->
                    DropdownMenuItem(text = { Text(kind.displayName) }, onClick = { adding = false; onAdd(kind) })
                }
            }
        }
    }) { modifier ->
        val list = sources
        if (list != null && list.isEmpty()) {
            EmptyState("No playlists yet", "Add one from your IPTV provider.", modifier, "Add playlist") { onAdd(Source.Kind.XTREAM) }
        } else {
            LazyColumn(
                modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(list.orEmpty(), key = { it.id }) { source ->
                    PlaylistCard(
                        source = source,
                        step = progress?.takeIf { it.sourceId == source.id && !it.done }?.step,
                        onEdit = { onEdit(source.id) },
                        onRefresh = { app.scope.launch { app.sync.sync(source.id) } },
                        onRemove = { removing = source },
                    )
                }
            }
        }
    }

    removing?.let { source ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = palette.surface2,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            title = { Text("Remove “${source.name}”?") },
            text = { Text("Its channels, movies, shows and guide are removed from Antenna. You can add it again at any time.") },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    app.scope.launch { app.library.deleteSource(source.id); deleteImported(app, source.url) }
                }) { Text("Remove", color = palette.live) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel", color = palette.inkSecondary) } },
        )
    }
}

@Composable
private fun PlaylistCard(source: Source, step: String?, onEdit: () -> Unit, onRefresh: () -> Unit, onRemove: () -> Unit) {
    val palette = AntennaPalette.colors
    var menu by remember { mutableStateOf(false) }
    val counts = buildList {
        add(count(source.channelCount, "channel"))
        if (source.supportsVOD || source.movieCount > 0) add(count(source.movieCount, "movie"))
        if (source.supportsVOD || source.seriesCount > 0) add(count(source.seriesCount, "show"))
    }
    val account = listOfNotNull(
        source.lastSyncedAt?.let { "Updated " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it.toEpochMilli())) },
        source.expiresAt?.let { "Expires " + DateFormat.getDateInstance().format(Date(it.toEpochMilli())) },
        source.maxConnections?.takeIf { it > 0 }?.let { "${source.activeConnections ?: 0} of $it connections" },
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface1,
        border = BorderStroke(0.75.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onEdit),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CinemaBadge(source.kind.displayName, palette.surface2, palette.accent)
                Text(source.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.inkPrimary)
                Text(counts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                if (account.isNotEmpty()) {
                    Text(account.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                }
                when {
                    step != null -> Text(step, style = MaterialTheme.typography.bodySmall, color = palette.accent)
                    source.needsPassword -> Text("Needs password", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    source.lastError != null -> Text(source.lastError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            if (step != null) {
                CircularProgressIndicator(Modifier.size(22.dp), color = palette.accent, strokeWidth = 2.dp)
            } else {
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.MoreVert, "Options for ${source.name}", tint = palette.inkSecondary)
                    }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit…") }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Refresh now") }, onClick = { menu = false; onRefresh() })
                        DropdownMenuItem(text = { Text("Remove…") }, onClick = { menu = false; onRemove() })
                    }
                }
            }
        }
    }
}

/** Playlist editor (ONB-3…ONB-6) styled in dark cinema cards and high-contrast pill buttons. */
@Composable
fun PlaylistEditorScreen(id: String?, kind: Source.Kind, onDone: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val palette = AntennaPalette.colors
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<Source?>(null) }
    var form by remember { mutableStateOf(if (id == null) PlaylistForm(kind) else null) }
    var advanced by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var allowSaveAnyway by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var pendingSource by remember { mutableStateOf<Source?>(null) }
    DisposableEffect(Unit) { onDispose { activeJob?.cancel() } }
    LaunchedEffect(id) {
        if (id != null) app.library.source(id)?.let { saved = it; form = PlaylistForm.of(it) } ?: onDone()
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { importPlaylist(context, uri) }
                .onSuccess { (name, url) -> form = form?.let { it.copy(url = url, name = it.name.ifBlank { name }) }; result = null; allowSaveAnyway = false }
                .onFailure { failed = true; result = "That file couldn't be read."; allowSaveAnyway = false }
        }
    }

    fun cancelCheck() {
        activeJob?.cancel()
        activeJob = null
        busy = false
        if (result == "Connecting…") result = null
    }
    fun report(text: String?, isFailure: Boolean, canSaveAnyway: Boolean = false) {
        result = text
        failed = isFailure
        allowSaveAnyway = canSaveAnyway
    }
    fun edit(change: PlaylistForm) {
        cancelCheck()
        form = change
        report(null, false)
    }
    fun saveSource(source: Source) {
        scope.launch {
            busy = true
            try {
                val latest = id?.let { app.library.source(it) }
                val finalSource = if (latest != null) form!!.toSource(latest) else source
                app.library.save(finalSource)
                app.scope.launch { app.sync.sync(finalSource.id) }
                onDone()
            } finally {
                busy = false
            }
        }
    }
    fun check(then: suspend (Source) -> Unit) {
        val current = form?.finished() ?: return
        form = current
        current.problem(saved)?.let { report(it, true); return }
        val built = current.toSource(saved)
        pendingSource = built
        activeJob?.cancel()
        activeJob = scope.launch {
            busy = true
            report("Connecting…", false)
            try {
                then(built)
            } finally {
                busy = false
                activeJob = null
            }
        }
    }

    PushedPage(if (id == null) "Add playlist" else "Edit playlist", { cancelCheck(); onDone() }) { modifier ->
        val f = form ?: return@PushedPage
        Column(
            modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CinemaBadge(f.kind.displayName, palette.surface2, palette.accent)
            Field("Name", f.name, words = true) { edit(f.copy(name = it.replace(NEWLINES, " "))) }
            val isFile = f.url.startsWith("file://")
            if (isFile) {
                Surface(shape = RoundedCornerShape(12.dp), color = palette.surface1, border = BorderStroke(0.75.dp, palette.hairline), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Playlist file imported", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { edit(f.copy(url = "")) }) { Text("Use link", color = palette.accent) }
                    }
                }
            } else {
                Field(
                    when (f.kind) {
                        Source.Kind.M3U -> "Playlist URL"
                        Source.Kind.XTREAM -> "Server"
                        Source.Kind.STALKER -> "Portal URL"
                    },
                    f.url,
                    KeyboardType.Uri,
                ) { edit(f.withURL(it)) }
            }
            when (f.kind) {
                Source.Kind.M3U -> {
                    if (f.offersXtream) CinemaSecondaryButton("Use Xtream Codes", onClick = { edit(f.usingXtream()) })
                    if (!isFile) CinemaSecondaryButton("Choose M3U file…", onClick = { pickFile.launch(arrayOf("*/*")) })
                }
                Source.Kind.XTREAM -> {
                    Field("Username", f.username) { edit(f.withUsername(it)) }
                    PasswordField(if (saved?.password != null) "Password (empty keeps saved)" else "Password", f.password) { edit(f.withPassword(it)) }
                }
                Source.Kind.STALKER -> Field("MAC address", f.mac) { edit(f.copy(mac = it.replace(NEWLINES, "").uppercase())) }
            }

            TextButton(onClick = { advanced = !advanced }) {
                Text(if (advanced) "Hide advanced options" else "Advanced options", color = palette.accent)
            }
            if (advanced) {
                Surface(shape = RoundedCornerShape(16.dp), color = palette.surface1, border = BorderStroke(0.75.dp, palette.hairline), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Toggle("Include live TV", f.includeLive) { edit(f.copy(includeLive = it)) }
                        if (f.kind != Source.Kind.M3U) Toggle("Include movies and shows", f.includeVOD) { edit(f.copy(includeVOD = it)) }
                        Toggle("Load provider guide automatically", f.autoLoadEPG) { edit(f.copy(autoLoadEPG = it)) }
                        Field("Guide (XMLTV) URL", f.epgURL, KeyboardType.Uri) { edit(f.copy(epgURL = it.replace(NEWLINES, ""))) }
                        Field("User agent", f.userAgent) { edit(f.copy(userAgent = it.replace(NEWLINES, " "))) }
                        Field("Backup server URLs, one per line", f.backupURLs, KeyboardType.Uri, singleLine = false) { edit(f.copy(backupURLs = it)) }
                    }
                }
            }

            if (busy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = palette.accent, strokeWidth = 2.dp)
                    Text("Connecting…", style = MaterialTheme.typography.bodyMedium, color = palette.accent, modifier = Modifier.weight(1f))
                    TextButton(onClick = { cancelCheck() }) { Text("Cancel", color = palette.inkSecondary) }
                }
            } else {
                result?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = if (failed) MaterialTheme.colorScheme.error else palette.accent)
                }
                if (allowSaveAnyway && saved == null && pendingSource != null) {
                    CinemaSecondaryButton("Save anyway", onClick = { pendingSource?.let(::saveSource) })
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CinemaPrimaryButton(
                    text = if (id == null) "Add playlist" else "Save",
                    enabled = !busy,
                    onClick = {
                        check { source ->
                            val error = if (saved == null) app.sync.test(source) else null
                            if (error != null) {
                                val rejected = error.contains("Login failed", true) || error.contains("Access denied", true)
                                report(error, true, canSaveAnyway = !rejected)
                                return@check
                            }
                            val latest = id?.let { app.library.source(it) }
                            app.library.save(if (latest != null) form!!.toSource(latest) else source)
                            app.scope.launch { app.sync.sync(source.id) }
                            onDone()
                        }
                    },
                )
                CinemaSecondaryButton(
                    text = "Test connection",
                    enabled = !busy,
                    onClick = {
                        check { source ->
                            app.sync.test(source).let { error ->
                                val rejected = error != null && (error.contains("Login failed", true) || error.contains("Access denied", true))
                                report(error ?: "Connected", error != null, canSaveAnyway = error != null && saved == null && !rejected)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun cinemaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = AntennaPalette.colors.surface1,
    unfocusedContainerColor = AntennaPalette.colors.surface1,
    focusedBorderColor = AntennaPalette.colors.accent,
    unfocusedBorderColor = AntennaPalette.colors.hairline,
    focusedTextColor = AntennaPalette.colors.inkPrimary,
    unfocusedTextColor = AntennaPalette.colors.inkPrimary,
    focusedLabelColor = AntennaPalette.colors.accent,
    unfocusedLabelColor = AntennaPalette.colors.inkSecondary,
    cursorColor = AntennaPalette.colors.accent,
)

@Composable
private fun Field(label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, words: Boolean = false, singleLine: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        shape = RoundedCornerShape(14.dp),
        colors = cinemaFieldColors(),
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            autoCorrectEnabled = words,
            capitalization = if (words) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
    )
}

@Composable
private fun PasswordField(label: String, value: String, onChange: (String) -> Unit) {
    var shown by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = cinemaFieldColors(),
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            IconButton(onClick = { shown = !shown }) {
                Icon(
                    if (shown) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    if (shown) "Hide password" else "Show password",
                    tint = AntennaPalette.colors.inkSecondary,
                )
            }
        },
    )
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val palette = AntennaPalette.colors
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = palette.inkPrimary, style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked = on,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedTrackColor = palette.surface3,
            ),
        )
    }
}

private val NEWLINES = Regex("[\\r\\n]+")
private fun count(n: Int, what: String) = if (n == 1) "1 $what" else "$n ${what}s"
private fun playlistFolder(context: Context) = File(context.filesDir, "playlists")

private suspend fun importPlaylist(context: Context, uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
    val copy = File(playlistFolder(context).apply { mkdirs() }, "${UUID.randomUUID()}.m3u")
    (context.contentResolver.openInputStream(uri) ?: error("unreadable")).use { from -> copy.outputStream().use { from.copyTo(it) } }
    (name?.substringBeforeLast('.') ?: "") to "file://${copy.path}"
}

private fun deleteImported(context: Context, url: String) {
    val file = File(url.removePrefix("file://"))
    if (url.startsWith("file://") && file.parentFile == playlistFolder(context)) file.delete()
}
