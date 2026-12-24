package app.tuner.mobile.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.CategoryNameStyle
import app.tuner.core.models.Channel
import app.tuner.core.skip.SkipMode
import app.tuner.data.Change
import app.tuner.mobile.R
import app.tuner.mobile.app
import kotlinx.coroutines.launch

/** Grouped dark cinema Settings hub (§16) with tinted icon tiles. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onPlaylists: () -> Unit,
    onHidden: () -> Unit,
    onPlayback: () -> Unit,
    onGuideLibrary: () -> Unit,
    onMetadata: () -> Unit,
    onAppearance: () -> Unit,
    onAbout: () -> Unit,
) {
    val app = LocalContext.current.app
    val sources by rememberSources()
    val accent = AntennaAccent.of(app.prefs.accentRaw)
    val palette = AntennaPalette.colors

    PushedPage(stringResource(R.string.settings), onBack) { modifier ->
        LazyColumn(
            modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                SettingsGroup("Library") {
                    SettingsRow(
                        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                        tint = Color(0xFF00A8CC),
                        title = "Playlists",
                        subtitle = sources?.let { if (it.size == 1) "1 playlist" else "${it.size} playlists" } ?: "Add, edit, refresh and remove",
                        onClick = onPlaylists,
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Filled.VisibilityOff,
                        tint = Color(0xFF64748B),
                        title = "Hidden",
                        subtitle = "Channels and categories you've hidden",
                        onClick = onHidden,
                    )
                }
            }
            item {
                SettingsGroup("Preferences") {
                    SettingsRow(
                        icon = Icons.Filled.PlayArrow,
                        tint = Color(0xFF22C55E),
                        title = "Playback",
                        subtitle = "Stream format, failover, Up Next, skip intro",
                        onClick = onPlayback,
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Filled.LiveTv,
                        tint = Color(0xFF3B82F6),
                        title = "Guide & Library",
                        subtitle = "Refresh intervals, channel numbers, categories",
                        onClick = onGuideLibrary,
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Filled.AutoAwesome,
                        tint = Color(0xFFA855F7),
                        title = "Metadata",
                        subtitle = if (app.prefs.metadataEnabled) "Online artwork & details on" else "Offline only",
                        onClick = onMetadata,
                    )
                }
            }
            item {
                SettingsGroup("App") {
                    SettingsRow(
                        icon = Icons.Filled.Palette,
                        tint = accent.darkColor,
                        title = "Appearance",
                        subtitle = "${if (app.prefs.followSystemAppearance) "Follow system" else "Always dark"} · ${accent.label}",
                        trailing = {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(palette.accent))
                        },
                        onClick = onAppearance,
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Filled.Info,
                        tint = Color(0xFF71717A),
                        title = "About",
                        subtitle = "Version and disclaimer",
                        onClick = onAbout,
                    )
                }
            }
        }
    }
}

@Composable
fun PlaybackSettingsScreen(onBack: () -> Unit) {
    val prefs = LocalContext.current.app.prefs
    val countdownChoices = listOf(0, 5, 10, 15, 20, 30)
    PushedPage("Playback", onBack) { modifier ->
        LazyColumn(modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                SettingsGroup("Live TV") {
                    SettingsValueRow(
                        title = "Live stream format",
                        subtitle = "Try HLS if channels stutter or won't start",
                        value = if (prefs.liveFormat == "hls") "HLS" else "Automatic",
                        onClick = { prefs.liveFormat = if (prefs.liveFormat == "hls") "ts" else "hls" },
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Automatic failover",
                        subtitle = "Try the same channel in other playlists if a stream drops",
                        checked = prefs.autoFailover,
                        onChange = { prefs.autoFailover = it },
                    )
                }
            }
            item {
                SettingsGroup("Movies & Shows") {
                    SettingsSwitchRow(
                        title = "Resume playback",
                        subtitle = "Continue movies and episodes where you left off",
                        checked = prefs.resumePlayback,
                        onChange = { prefs.resumePlayback = it },
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Autoplay next episode",
                        checked = prefs.autoplayNextEpisode,
                        onChange = { prefs.autoplayNextEpisode = it },
                    )
                    SettingsDivider()
                    SettingsValueRow(
                        title = "Up Next countdown",
                        value = if (prefs.upNextCountdown == 0) "Off" else "${prefs.upNextCountdown}s",
                        onClick = { prefs.upNextCountdown = cycle(countdownChoices, prefs.upNextCountdown) },
                    )
                    SettingsDivider()
                    SettingsValueRow(
                        title = "Skip intro and credits",
                        subtitle = "Uses public intro databases when available",
                        value = when (prefs.skipSegments) {
                            SkipMode.BUTTON -> "Show button"
                            SkipMode.AUTOMATIC -> "Automatic"
                            SkipMode.OFF -> "Off"
                        },
                        onClick = { prefs.skipSegmentsRaw = cycle(SkipMode.entries.map { it.raw }, prefs.skipSegmentsRaw) },
                    )
                }
            }
        }
    }
}

@Composable
fun GuideLibrarySettingsScreen(onBack: () -> Unit) {
    val prefs = LocalContext.current.app.prefs
    val liveIntervals = listOf(0, 3, 6, 12, 24)
    val vodIntervals = listOf(0, 12, 24, 48, 168)
    PushedPage("Guide & Library", onBack) { modifier ->
        LazyColumn(modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                SettingsGroup("Refresh") {
                    SettingsValueRow(
                        title = "Channels and guide",
                        subtitle = "Checked shortly after launch",
                        value = refreshLabel(prefs.liveRefreshHours),
                        onClick = { prefs.liveRefreshHours = cycle(liveIntervals, prefs.liveRefreshHours) },
                    )
                    SettingsDivider()
                    SettingsValueRow(
                        title = "Movies and shows",
                        value = refreshLabel(prefs.vodRefreshHours),
                        onClick = { prefs.vodRefreshHours = cycle(vodIntervals, prefs.vodRefreshHours) },
                    )
                }
            }
            item {
                SettingsGroup("Display") {
                    SettingsSwitchRow(
                        title = "Show channel numbers",
                        subtitle = "Display numbers beside names in Live TV",
                        checked = prefs.showChannelNumbers,
                        onChange = { prefs.showChannelNumbers = it },
                    )
                    SettingsDivider()
                    SettingsValueRow(
                        title = "Category names",
                        value = when (prefs.categoryNameStyle) {
                            CategoryNameStyle.AUTOMATIC -> "English"
                            CategoryNameStyle.ARABIC -> "Arabic"
                            CategoryNameStyle.ORIGINAL -> "Original"
                        },
                        onClick = {
                            prefs.categoryNameStyleRaw = cycle(CategoryNameStyle.entries.map { it.raw }, prefs.categoryNameStyleRaw)
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun MetadataSettingsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val prefs = app.prefs
    val scope = rememberCoroutineScope()
    val palette = AntennaPalette.colors
    var cleared by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    PushedPage("Metadata", onBack) { modifier ->
        LazyColumn(modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                SettingsGroup("Online Catalogues") {
                    SettingsSwitchRow(
                        title = "Online metadata",
                        subtitle = "Fetch backdrops, title logos, cast and IMDb ratings from Cinemeta",
                        checked = prefs.metadataEnabled,
                        onChange = { prefs.metadataEnabled = it },
                    )
                }
            }
            item {
                SettingsGroup("Cache") {
                    SettingsValueRow(
                        title = "Clear metadata cache",
                        subtitle = if (cleared) "Cache cleared" else "Cached artwork details and ratings will be re-fetched",
                        value = "Clear",
                        valueColor = palette.live,
                        onClick = { confirmClear = true },
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = palette.surface2,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            title = { Text("Clear metadata cache?") },
            text = { Text("Cached plots, cast lists, logos and ratings will be removed and fetched again as you browse.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch { app.library.clear(); cleared = true }
                }) { Text("Clear", color = palette.live) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = palette.inkSecondary) } },
        )
    }
}

@Composable
fun AppearanceSettingsScreen(onBack: () -> Unit) {
    val prefs = LocalContext.current.app.prefs
    val palette = AntennaPalette.colors
    val currentAccent = AntennaAccent.of(prefs.accentRaw)

    PushedPage("Appearance", onBack) { modifier ->
        LazyColumn(modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                SettingsGroup("Theme") {
                    SettingsSwitchRow(
                        title = "Follow system appearance",
                        subtitle = "When off, Antenna always uses its dark cinema theme",
                        checked = prefs.followSystemAppearance,
                        onChange = { prefs.followSystemAppearance = it },
                    )
                }
            }
            item {
                SettingsGroup("Accent Color") {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Used for active tabs, live progress bars, and highlights.", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            AntennaAccent.entries.forEach { accent ->
                                val selected = accent == currentAccent
                                val swatch = if (palette.isDark) accent.darkColor else accent.lightColor
                                val scale by animateFloatAsState(
                                    targetValue = if (selected) 1.12f else 1f,
                                    animationSpec = cinemaSpring(),
                                    label = "accentSwatchScale",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .graphicsLayer { scaleX = scale; scaleY = scale }
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .then(if (selected) Modifier.border(2.5.dp, palette.inkPrimary, CircleShape) else Modifier)
                                        .clickable { prefs.accentRaw = accent.raw },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(Icons.Filled.Check, accent.label, tint = if (palette.isDark) Color(0xFF09090D) else Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Text(currentAccent.label, style = MaterialTheme.typography.labelLarge, color = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
fun AboutSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = AntennaPalette.colors
    val info = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull() }
    PushedPage("About", onBack) { modifier ->
        Column(
            modifier.fillMaxSize().navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface1,
                border = BorderStroke(0.75.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = CircleShape, color = palette.accent.copy(alpha = 0.16f), modifier = Modifier.size(52.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.LiveTv, null, tint = palette.accent, modifier = Modifier.size(26.dp))
                        }
                    }
                    Text("Antenna", style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
                    Text("Version ${info?.versionName ?: "?"} (${info?.longVersionCode ?: 0})", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                    HorizontalDivider(thickness = 0.5.dp, color = palette.hairline, modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "Antenna doesn't provide any channels, movies or shows. You're responsible for the playlists you add.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                    )
                }
            }
        }
    }
}

/** Settings → Hidden: unhide channels and categories hidden from Live TV / Movies / Shows. */
@Composable
fun HiddenScreen(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val palette = AntennaPalette.colors
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Triple<String, String, CategoryKind>>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        suspend fun load() { channels = app.library.hiddenChannels(); categories = app.library.hiddenCategories(); loaded = true }
        load()
        app.database.changes.collect { if (it != Change.GUIDE) load() }
    }
    PushedPage("Hidden", onBack) { modifier ->
        if (loaded && channels.isEmpty() && categories.isEmpty()) {
            EmptyState("Nothing is hidden", "Hold a channel or category in Live TV to hide it.", modifier)
        } else {
            LazyColumn(
                modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(categories, key = { "category" + it.first }) { (id, name, kind) ->
                    HiddenRow(
                        name = name,
                        detail = when (kind) { CategoryKind.LIVE -> "Live TV category"; CategoryKind.MOVIE -> "Movies category"; else -> "TV Shows category" },
                        onShow = { app.scope.launch { app.library.setCategoryHidden(id, false) } },
                    )
                }
                items(channels, key = { "channel" + it.id }) { channel ->
                    HiddenRow(channel.displayName, "Channel") { app.scope.launch { app.library.setChannelHidden(channel.id, false) } }
                }
            }
        }
    }
}

@Composable
private fun HiddenRow(name: String, detail: String, onShow: () -> Unit) {
    val palette = AntennaPalette.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface1,
        border = BorderStroke(0.75.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
            }
            TextButton(onClick = onShow) { Text("Show", color = palette.accent) }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    val palette = AntennaPalette.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkTertiary,
            modifier = Modifier.padding(start = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.surface1,
            border = BorderStroke(0.75.dp, palette.hairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = AntennaPalette.colors.hairline, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val palette = AntennaPalette.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(shape = RoundedCornerShape(10.dp), color = tint.copy(alpha = 0.18f), modifier = Modifier.size(34.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp)) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.inkPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
            }
        }
        if (trailing != null) { trailing(); Spacer(Modifier.size(4.dp)) }
        Icon(Icons.Filled.ChevronRight, null, tint = palette.inkTertiary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingsSwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = AntennaPalette.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedTrackColor = palette.surface3,
            ),
        )
    }
}

@Composable
private fun SettingsValueRow(title: String, subtitle: String? = null, value: String, valueColor: Color = AntennaPalette.colors.accent, onClick: () -> Unit) {
    val palette = AntennaPalette.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        }
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}

private fun <T> cycle(list: List<T>, current: T): T = list[(list.indexOf(current) + 1) % list.size]

private fun refreshLabel(hours: Int): String = when {
    hours == 0 -> "Manual"
    hours == 168 -> "7 days"
    hours >= 24 && hours % 24 == 0 -> "${hours / 24}d"
    else -> "${hours}h"
}
