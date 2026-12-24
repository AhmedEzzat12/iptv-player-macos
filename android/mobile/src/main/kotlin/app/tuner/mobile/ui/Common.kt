package app.tuner.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tuner.core.models.Source
import app.tuner.data.Change
import app.tuner.mobile.R
import app.tuner.mobile.app
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val CLOCK = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val DAY = DateTimeFormatter.ofPattern("EEEE d MMM")

internal fun clock(at: Instant): String = CLOCK.format(at.atZone(ZoneId.systemDefault()))
internal fun day(at: Instant): String = DAY.format(at.atZone(ZoneId.systemDefault()))

/** The playlists, kept current; null until they've loaded once, so Welcome never flashes at launch (ONB-2). */
@Composable
internal fun rememberSources(): State<List<Source>?> {
    val app = LocalContext.current.app
    return produceState<List<Source>?>(initialValue = null) {
        suspend fun load() { value = runCatching { app.library.sources() }.getOrDefault(value ?: emptyList()) }
        load()
        app.database.changes.collect { if (it == Change.LIBRARY) load() }
    }
}

/** A pushed page over the tabs (Settings, Playlists, Editor): sleek dark cinema top bar and obsidian canvas. */
@Composable
internal fun PushedPage(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    val palette = AntennaPalette.colors
    Column(Modifier.fillMaxSize().background(palette.canvas)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CinemaCircleButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBack,
                size = 38.dp,
                tint = palette.inkPrimary,
                container = palette.surface2,
                borderColor = palette.hairline,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                actions()
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
        content(Modifier.weight(1f).fillMaxWidth())
    }
}

/** An empty page's message, with at most one cinema pill action. Pass `scrollable = false` inside a `LazyColumn`. */
@Composable
internal fun EmptyState(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    action: String? = null,
    scrollable: Boolean = true,
    onAction: () -> Unit = {},
) {
    val palette = AntennaPalette.colors
    val container = if (scrollable) {
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
    } else {
        modifier.fillMaxWidth()
    }
    Column(
        container.padding(horizontal = 32.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary, textAlign = TextAlign.Center)
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary, textAlign = TextAlign.Center) }
        action?.let {
            Spacer(Modifier.height(6.dp))
            CinemaPrimaryButton(text = it, onClick = onAction)
        }
    }
}

internal data class SheetAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** Dark cinema modal action sheet for long-press menus (channels, categories, titles, episodes). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    val palette = AntennaPalette.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface1,
        contentColor = palette.inkPrimary,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline, modifier = Modifier.padding(vertical = 4.dp))
        actions.forEach { action ->
            ListItem(
                headlineContent = { Text(action.label, color = palette.inkPrimary, style = MaterialTheme.typography.bodyLarge) },
                leadingContent = { Icon(action.icon, null, tint = palette.inkSecondary, modifier = Modifier.size(22.dp)) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth().clickable { onDismiss(); action.onClick() },
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
internal fun RenameDialog(
    title: String,
    current: String,
    original: String,
    onRename: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = AntennaPalette.colors
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface2,
        titleContentColor = palette.inkPrimary,
        textContentColor = palette.inkSecondary,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                placeholder = { Text(original) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(name.trim().takeIf { it.isNotEmpty() && it != original }); onDismiss() }) {
                Text("Save", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.inkSecondary) }
        },
    )
}
