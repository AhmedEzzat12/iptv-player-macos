package app.tuner.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.crossfade

/** How much a focused card grows (Appendix D → Focus). `FocusBleed` leaves room for it at the start of a row. */
const val CARD_FOCUS_SCALE = 1.08f

/** Card sizes, the same everywhere: posters six to a row beside the rail, landscape cards three and a bit. */
object CardSize {
    const val POSTER = 124
    const val WIDE = 248
    const val CHANNEL = 200
}

private val cardShape = RoundedCornerShape(12.dp)

/** The focused card's lift: a white rim and a soft shadow-glow, so focus reads on dark and bright artwork alike. */
@Composable
private fun cardBorder() = CardDefaults.border(
    focusedBorder = Border(BorderStroke(2.5.dp, Color.White.copy(alpha = 0.95f)), shape = cardShape),
)

@Composable
private fun cardGlow() = CardDefaults.glow(focusedGlow = Glow(elevationColor = Color.Black.copy(alpha = 0.8f), elevation = 18.dp))

/**
 * Artwork with its title as the placeholder: surface-coloured, never a spinner (Appendix D → Images). The title stays
 * until the picture has actually loaded, since provider image servers often answer with nothing.
 */
@Composable
fun Artwork(url: String?, title: String, modifier: Modifier = Modifier, fit: Boolean = false, titleLines: Int = 3) {
    var loaded by remember(url) { mutableStateOf(false) }
    Box(modifier.background(Brush.verticalGradient(listOf(TunerColors.raised, TunerColors.surface))), contentAlignment = Alignment.Center) {
        if (url == null || !loaded) {
            Text(title, Modifier.padding(12.dp), maxLines = titleLines, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall, color = TunerColors.secondary)
        }
        if (url != null) AsyncImage(url, null, if (fit) Modifier.fillMaxSize().padding(18.dp) else Modifier.fillMaxSize(),
            contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, onSuccess = { loaded = true })
    }
}

/** The title and caption under a card; brighter while the card has focus, like the Apple TV app's. */
@Composable
private fun CardCaption(title: String, subtitle: String?, focused: Boolean, detail: String? = null) {
    Spacer(Modifier.height(10.dp))
    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall,
        color = if (focused) Color.White else Color.White.copy(alpha = 0.86f))
    if (subtitle != null) Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
        color = if (focused) TunerColors.secondary else TunerColors.tertiary, style = MaterialTheme.typography.bodySmall)
    if (detail != null) {
        Spacer(Modifier.height(4.dp))
        Text(detail, maxLines = 2, overflow = TextOverflow.Ellipsis, color = TunerColors.tertiary, style = MaterialTheme.typography.bodySmall)
    }
}

/** A 2:3 poster card with the title under it. */
@Composable
fun PosterCard(title: String, imageURL: String?, subtitle: String? = null, width: Int = CardSize.POSTER, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(Modifier.width(width.dp)) {
        Card(onClick = onClick, onLongClick = onLongClick, interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            scale = CardDefaults.scale(focusedScale = CARD_FOCUS_SCALE), shape = CardDefaults.shape(cardShape),
            border = cardBorder(), glow = cardGlow(),
            colors = CardDefaults.colors(containerColor = TunerColors.surface)) {
            Artwork(imageURL, title, Modifier.fillMaxSize(), titleLines = 4)
        }
        CardCaption(title, subtitle, focused)
    }
}

/** A 16:9 card (Continue Watching, channels, episodes) with an optional progress bar and badge. */
@Composable
fun WideCard(
    title: String, subtitle: String?, imageURL: String?, progress: Double? = null, width: Int = CardSize.WIDE,
    fitImage: Boolean = false, badge: String? = null, detail: String? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(Modifier.width(width.dp)) {
        Card(onClick = onClick, onLongClick = onLongClick, interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            scale = CardDefaults.scale(focusedScale = CARD_FOCUS_SCALE), shape = CardDefaults.shape(cardShape),
            border = cardBorder(), glow = cardGlow(),
            colors = CardDefaults.colors(containerColor = TunerColors.surface)) {
            Box(Modifier.fillMaxSize()) {
                Artwork(imageURL, title, Modifier.fillMaxSize(), fit = fitImage)
                if (badge != null) Text(badge, style = Eyebrow, color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                        .background(if (badge == "LIVE") TunerColors.live else Color.Black.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp))
                if (progress != null) ProgressLine(progress, Modifier.align(Alignment.BottomStart).padding(10.dp))
            }
        }
        CardCaption(title, subtitle, focused, detail)
    }
}

/**
 * Full-screen artwork (a backdrop and the fades over it) rendered into its own offscreen layer. The layer is drawn
 * again only when what's inside changes (a new picture loading), so each frame composites one textured quad instead
 * of the picture plus every full-screen gradient: TV GPUs redraw the whole screen on every frame, and those fills were
 * what made the Home and title pages miss nearly every frame on the TCL TV. `alpha` fades the cached layer (no redraw).
 */
fun Modifier.artworkLayer(alpha: Float = 1f): Modifier = fillMaxSize().graphicsLayer {
    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
    this.alpha = alpha
}

/**
 * A full-screen backdrop for inside an `artworkLayer`. It appears in one step rather than with Coil's fade-in: each
 * frame of a fade redrew the whole cached layer (picture and gradients), the slowest frames left when opening a title.
 */
@Composable
fun BackdropImage(url: String, modifier: Modifier = Modifier) {
    AsyncImage(rememberNoFade(url), null, modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
}

/**
 * An image request that shows the picture at once instead of fading it in (the app's default). Each frame of a fade
 * redraws the whole screen on TV GPUs, and inside a cached layer (`artworkLayer`) it re-renders the layer every frame:
 * a poster fading in on a title page cost a run of 27 ms frames.
 */
@Composable
fun rememberNoFade(url: String): coil3.request.ImageRequest {
    val context = coil3.compose.LocalPlatformContext.current
    return remember(url) { coil3.request.ImageRequest.Builder(context).data(url).crossfade(false).build() }
}

/**
 * Text cut to about what `maxLines` can show, so layout shapes a few lines rather than a whole provider plot or cast
 * list (2–3 ms per text on the TV, most of a title page's first frame). Text still ellipsizes where it overflows.
 */
fun String.forLines(maxChars: Int): String = if (length <= maxChars) this else take(maxChars)

/** A thin rounded progress bar: a white fill on a translucent track (the Apple TV app's, over artwork). */
@Composable
fun ProgressLine(fraction: Double, modifier: Modifier = Modifier, color: Color = Color.White) {
    Box(modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(2.dp))) {
        Box(Modifier.fillMaxWidth(fraction.toFloat().coerceIn(0f, 1f)).height(4.dp).background(color, RoundedCornerShape(2.dp)))
    }
}

/**
 * The Apple TV app's capsule button: translucent while unfocused, white with dark text and a slight lift when focused.
 * Every button looks the same until focused, so the white one is always the one OK will press.
 */
@Composable
fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    // A selected option (a season, a category, a playlist type) keeps a brighter fill and a tick while unfocused.
    val shownIcon = icon ?: if (selected) Icons.Filled.Check else null
    Button(
        onClick = onClick, onLongClick = onLongClick, modifier = modifier.height(44.dp),
        shape = ButtonDefaults.shape(CircleShape),
        colors = ButtonDefaults.colors(containerColor = if (selected) Color.White.copy(alpha = 0.3f) else TunerColors.glass, contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = TunerColors.onFocus,
            pressedContainerColor = Color.White.copy(alpha = 0.8f), pressedContentColor = TunerColors.onFocus),
        scale = ButtonDefaults.scale(focusedScale = 1.06f),
        glow = ButtonDefaults.glow(focusedGlow = Glow(Color.Black.copy(alpha = 0.6f), 12.dp)),
        contentPadding = PaddingValues(start = if (shownIcon != null) 18.dp else 24.dp, end = 24.dp),
    ) {
        if (shownIcon != null) {
            Icon(shownIcon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}

/** A round glass button with an icon (favourite, more): white when focused. */
@Composable
fun RoundButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null) {
    IconButton(
        onClick = onClick, modifier = modifier.size(44.dp),
        colors = IconButtonDefaults.colors(containerColor = TunerColors.glass, contentColor = tint ?: Color.White,
            focusedContainerColor = Color.White, focusedContentColor = tint ?: TunerColors.onFocus),
        scale = IconButtonDefaults.scale(focusedScale = 1.08f),
    ) {
        Icon(icon, contentDescription, Modifier.size(22.dp))
    }
}

/** A row's title, with an optional quieter note after it ("Favorites", "3 episodes"). */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, note: String? = null) {
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = TunerColors.tertiary, modifier = Modifier.padding(bottom = 2.dp))
    }
}

/** A titled horizontal row (Home shelves, search results). */
@Composable
fun <T> Shelf(
    title: String, items: List<T>, key: (T) -> String, focusFirst: Boolean = false, note: String? = null,
    /** Where the title and first card start. Home passes the page margin and lets its rows run to the screen's edge, so
     * cards scrolled past the first slide out under the rail (as on the Apple TV) instead of being cut off at the margin. */
    startInset: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) return
    // The first card takes focus once, when the page first shows it. Keyed on the first item, it took focus again
    // whenever the row changed (Continue Watching reorders after anything is watched, and Home reloads on every
    // database change) or the card scrolled back into view: coming back from a title or the player always landed on
    // the first Continue Watching card.
    var tookFocus by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 22.dp)) {
        SectionHeader(title, Modifier.padding(start = startInset), note = note)
        // Vertical room so a focused (grown) card and its glow never reach the row title above.
        LazyRow(if (startInset == 0.dp) Modifier.bleedStart() else Modifier, horizontalArrangement = Arrangement.spacedBy(22.dp),
            contentPadding = PaddingValues(start = if (startInset == 0.dp) FocusBleed else startInset, end = 48.dp, top = 14.dp, bottom = 6.dp)) {
            items(items.size, key = { key(items[it]) }) { i ->
                Box(Modifier.rememberedFocus("$title/${key(items[i])}").then(if (focusFirst && i == 0 && !tookFocus) Modifier.initialFocus().onFocusChanged { if (it.hasFocus) tookFocus = true } else Modifier)) { content(items[i]) }
            }
        }
    }
}

/**
 * One row in a side list (categories on Live TV, Movies and TV Shows): 38 dp, so a dozen fit on screen (ListItem's
 * 48 dp fitted nine), and the selected one stays marked while focus is elsewhere on the page.
 */
@Composable
fun SideListRow(name: String, selected: Boolean, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    androidx.tv.material3.Surface(
        onClick = onClick, onLongClick = onLongClick, modifier = modifier.fillMaxWidth().height(38.dp),
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
            contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.8f),
            focusedContainerColor = Color.White, focusedContentColor = TunerColors.onFocus,
        ),
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else null)
        }
    }
}

/** A page's title: small, like the Apple TV app's, so the content gets the screen. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = modifier.padding(bottom = 8.dp))
}

@Composable
fun Placeholder(text: String, detail: String? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = MaterialTheme.typography.titleMedium, color = TunerColors.secondary)
            if (detail != null) {
                Spacer(Modifier.height(6.dp))
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = TunerColors.tertiary)
            }
        }
    }
}
