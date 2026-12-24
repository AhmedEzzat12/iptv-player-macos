package app.tuner.mobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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

/** A page pushed over the tabs: a title and a way back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PushedPage(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}, content: @Composable (Modifier) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
                actions = { actions() },
            )
        },
    ) { padding -> content(Modifier.padding(padding)) }
}

/** An empty page's message, with at most one thing to do about it. */
@Composable
internal fun EmptyState(title: String, detail: String? = null, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        // Scrolls so that pulling to refresh works on an empty list too.
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        action?.let { Button(onClick = onAction) { Text(it) } }
    }
}

internal data class SheetAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** A long press's menu (channels, categories). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        actions.forEach { action ->
            ListItem(
                headlineContent = { Text(action.label) },
                leadingContent = { Icon(action.icon, null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth().clickable { onDismiss(); action.onClick() },
            )
        }
        Box(Modifier.padding(8.dp))
    }
}

@Composable
internal fun RenameDialog(title: String, current: String, original: String, onRename: (String?) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, placeholder = { Text(original) }, singleLine = true) },
        confirmButton = {
            // An empty name, or the provider's own, means no alias.
            TextButton(onClick = { onRename(name.trim().takeIf { it.isNotEmpty() && it != original }); onDismiss() }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
