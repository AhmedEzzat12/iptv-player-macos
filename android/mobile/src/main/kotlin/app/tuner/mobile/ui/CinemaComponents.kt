package app.tuner.mobile.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tuner.core.models.Channel
import app.tuner.core.models.Program
import app.tuner.mobile.R
import coil3.compose.AsyncImage
import java.time.Instant
import kotlin.math.absoluteValue
import kotlin.math.ceil

/** Bottom scroll clearance so content stays clear of the floating capsule nav bar. */
internal val BOTTOM_BAR_CLEARANCE = 104.dp

/** Curated cinema fallback gradients when artwork is missing or loading (never flat grey, never spinners). */
private val FallbackPalettes = listOf(
    listOf(Color(0xFF1F2B52), Color(0xFF0E1326)), // deep indigo
    listOf(Color(0xFF133A42), Color(0xFF091A1E)), // cinema teal
    listOf(Color(0xFF471C2E), Color(0xFF1D0B14)), // burgundy
    listOf(Color(0xFF283244), Color(0xFF11151F)), // slate
    listOf(Color(0xFF4A3118), Color(0xFF1E130A)), // amber-umber
    listOf(Color(0xFF173D2B), Color(0xFF0A1B13)), // emerald
)

internal fun fallbackBrush(seed: String): Brush {
    val pair = FallbackPalettes[seed.hashCode().absoluteValue % FallbackPalettes.size]
    return Brush.linearGradient(colors = pair)
}

internal fun formatTimeLeft(seconds: Double): String {
    val s = seconds.coerceAtLeast(0.0)
    if (s < 60) return "< 1 min left"
    val mins = ceil(s / 60.0).toInt()
    val hours = mins / 60
    val rem = mins % 60
    return if (hours > 0) "${hours}h ${rem}m left" else "$mins min left"
}

internal fun formatDuration(seconds: Int): String {
    val mins = (seconds / 60).coerceAtLeast(1)
    val hours = mins / 60
    val rem = mins % 60
    return if (hours > 0 && rem > 0) "${hours}h ${rem}m" else if (hours > 0) "${hours}h" else "$mins min"
}

/**
 * Multi-source artwork loader with deterministic cinema gradient fallback (MET-3, A11Y-2).
 * Tries each non-blank URL in order when an earlier URL fails to load.
 */
@Composable
fun ArtworkImage(
    urls: List<String?>,
    title: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    fallbackIcon: ImageVector? = null,
    showTitleFallback: Boolean = true,
) {
    val clean = remember(urls) { urls.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.distinct() }
    var candidateIndex by remember(clean) { mutableIntStateOf(0) }
    var loaded by remember(clean, candidateIndex) { mutableStateOf(false) }
    val activeUrl = clean.getOrNull(candidateIndex)
    val fallbackAlpha by animateFloatAsState(
        targetValue = if (loaded) 0f else 1f,
        animationSpec = tween(180, easing = CinemaEaseOut),
        label = "artworkFallbackAlpha",
    )

    Box(modifier.background(fallbackBrush(title)), contentAlignment = Alignment.Center) {
        if (fallbackAlpha > 0f) {
            Column(
                modifier = Modifier.padding(10.dp).graphicsLayer { alpha = fallbackAlpha },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (fallbackIcon != null) {
                    Icon(fallbackIcon, contentDescription = null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(28.dp))
                }
                if (showTitleFallback && title.isNotBlank()) {
                    Text(
                        text = title,
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (activeUrl != null) {
            AsyncImage(
                model = activeUrl,
                contentDescription = null,
                contentScale = contentScale,
                alignment = alignment,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { loaded = true },
                onError = {
                    if (candidateIndex + 1 < clean.size) candidateIndex++
                },
            )
        }
    }
}

/** Slim crisp progress indicator pinned along the bottom edge of artwork. */
@Composable
fun ArtworkProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = AntennaPalette.colors.accent) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.24f), RoundedCornerShape(2.dp))) {
        Box(Modifier.fillMaxWidth(clamped).height(3.dp).background(color, RoundedCornerShape(2.dp)))
    }
}

@Composable
fun CinemaBadge(
    text: String,
    background: Color,
    contentColor: Color = Color.White,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, shape = RoundedCornerShape(6.dp), color = background, contentColor = contentColor) {
        Text(
            text = text.uppercase(),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
            maxLines = 1,
        )
    }
}

/** High-contrast primary pill button (Apple TV / Netflix style white fill on dark cinema canvases). */
@Composable
fun CinemaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF0A0A0E),
            disabledContainerColor = Color.White.copy(alpha = 0.25f),
            disabledContentColor = Color.White.copy(alpha = 0.55f),
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
        modifier = modifier.height(46.dp).cinemaPressScale(interaction, pressedScale = 0.95f),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

/** Secondary dark translucent pill with a crisp hairline border (no fake specular sheen). */
@Composable
fun CinemaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(50),
        color = Color(0xB3191922),
        contentColor = if (enabled) Color.White else Color.White.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, Color(if (enabled) 0x2EFFFFFF else 0x16FFFFFF)),
        modifier = modifier.height(46.dp).cinemaPressScale(interaction, pressedScale = 0.95f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Floating circular button for Back, Settings, Favorite, Sort, and More actions. */
@Composable
fun CinemaCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    tint: Color = Color.White,
    container: Color = AntennaPalette.colors.floatingButton,
    borderColor: Color = Color(0x26FFFFFF),
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        color = container,
        contentColor = tint,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier.size(size).cinemaPressScale(interaction, pressedScale = 0.92f).semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/** Sleek pill chip supporting optional long-press (categories, filters, seasons). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CinemaChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
) {
    val palette = AntennaPalette.colors
    val bg = if (selected) palette.inkPrimary else palette.surface2
    val fg = if (selected) palette.canvas else palette.inkSecondary
    val border = if (selected) Color.Transparent else palette.hairline
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        contentColor = fg,
        border = BorderStroke(0.75.dp, border),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .combinedClickable(
                role = Role.Tab,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = "Options".takeIf { onLongClick != null },
            )
            .semantics { this.selected = selected },
    ) {
        Row(
            modifier = Modifier.heightIn(min = 36.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(15.dp))
        }
    }
}

/** Sleek pill-shaped search input matching dark streaming apps (no boxy Material outline). */
@Composable
fun CinemaSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onSearch: (() -> Unit)? = null,
) {
    val palette = AntennaPalette.colors
    Surface(
        shape = RoundedCornerShape(50),
        color = palette.surface1,
        border = BorderStroke(0.75.dp, palette.hairline),
        modifier = modifier.fillMaxWidth().height(46.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(placeholder, color = palette.inkTertiary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.inkPrimary),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Inline cinema header for tab roots (replaces the boxy Material TopAppBar). */
@Composable
fun TabHeader(
    title: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    extraActions: @Composable () -> Unit = {},
) {
    val palette = AntennaPalette.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = palette.inkPrimary, maxLines = 1)
            if (count != null && count > 0) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkTertiary,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            extraActions()
            CinemaCircleButton(
                icon = Icons.Filled.Settings,
                contentDescription = stringResource(R.string.settings),
                onClick = onOpenSettings,
                size = 38.dp,
                tint = palette.inkPrimary,
                container = palette.surface2,
                borderColor = palette.hairline,
            )
        }
    }
}

/** Section header + content with generous vertical rhythm. */
@Composable
fun ShelfSection(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val palette = AntennaPalette.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1)
                }
            }
            if (actionLabel != null && onAction != null) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickable(onClick = onAction).padding(vertical = 4.dp, horizontal = 4.dp),
                )
            }
        }
        content()
    }
}

/** 2:3 cinematic poster card used in shelves and grids. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PosterCard(
    title: String,
    imageURLs: List<String?>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    width: Dp? = 128.dp,
    badge: String? = null,
    progress: Float? = null,
    watched: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = AntennaPalette.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .cinemaPressScale(interaction, pressedScale = 0.96f)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .border(0.5.dp, palette.hairline, RoundedCornerShape(12.dp)),
        ) {
            ArtworkImage(imageURLs, title, Modifier.fillMaxSize())
            if (watched) {
                Surface(
                    shape = CircleShape,
                    color = palette.accent,
                    contentColor = palette.onAccent,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, contentDescription = "Watched", modifier = Modifier.size(13.dp))
                    }
                }
            } else if (!badge.isNullOrBlank()) {
                CinemaBadge(
                    text = badge,
                    background = Color(0xCC0C0C12),
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                )
            }
            if (progress != null && progress > 0f) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))),
                )
                ArtworkProgressBar(
                    progress = progress,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp, vertical = 7.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp), color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** 16:9 card for Continue Watching and Up Next shelves. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LandscapeCard(
    title: String,
    imageURLs: List<String?>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    caption: String? = null,
    width: Dp = 256.dp,
    progress: Float? = null,
    badge: String? = null,
    badgeIsLive: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = AntennaPalette.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .width(width)
            .cinemaPressScale(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .border(0.5.dp, palette.hairline, RoundedCornerShape(14.dp)),
        ) {
            ArtworkImage(imageURLs, title, Modifier.fillMaxSize())
            if (!badge.isNullOrBlank()) {
                CinemaBadge(
                    text = badge,
                    background = if (badgeIsLive) palette.live else palette.accent,
                    contentColor = if (badgeIsLive) Color.White else palette.onAccent,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                )
            }
            if (progress != null && progress > 0f) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))),
                )
                ArtworkProgressBar(
                    progress = progress,
                    color = if (badgeIsLive) palette.live else palette.accent,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 10.dp, vertical = 9.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!caption.isNullOrBlank()) {
                Text(caption, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = palette.inkTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Wide editorial feature card (Apple TV / iPhone `VODFeatureCard` counterpart) for Top Rated on Home. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeatureCard(
    title: String,
    subtitle: String?,
    ratingText: String?,
    imageURLs: List<String?>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 296.dp,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = AntennaPalette.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .width(width)
            .aspectRatio(16f / 9f)
            .cinemaPressScale(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .border(0.75.dp, palette.hairline, RoundedCornerShape(16.dp))
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        ArtworkImage(imageURLs, title, Modifier.fillMaxSize(), alignment = Alignment.TopCenter)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.35f to Color.Transparent,
                    0.75f to Color.Black.copy(alpha = 0.58f),
                    1.0f to Color.Black.copy(alpha = 0.88f),
                ),
            ),
        )
        if (!ratingText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xB80A0A0F),
                border = BorderStroke(0.5.dp, Color(0x2EFFFFFF)),
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            ) {
                Text(
                    text = ratingText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.2.sp),
                    color = Color(0xFFF5B942),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Ambient-tinted 16:9 Live TV card showing the channel logo, live pill, current programme, and remaining time. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnNowCard(
    channel: Channel,
    program: Program?,
    now: Instant,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 248.dp,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = AntennaPalette.colors
    val ambient = rememberAmbientColor(listOf(program?.iconURL, channel.logoURL))
    val base = ambient ?: Color(0xFF1A2233)
    val cardGradient = Brush.linearGradient(
        listOf(
            Color(
                red = (base.red * 1.15f).coerceAtMost(1f),
                green = (base.green * 1.15f).coerceAtMost(1f),
                blue = (base.blue * 1.15f).coerceAtMost(1f),
                alpha = 1f,
            ),
            Color(0xFF0F1016),
        ),
    )

    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .width(width)
            .aspectRatio(16f / 9f)
            .cinemaPressScale(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .background(cardGradient)
            .border(0.75.dp, palette.hairline, RoundedCornerShape(16.dp))
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        if (!program?.iconURL.isNullOrBlank()) {
            ArtworkImage(listOf(program.iconURL), program.title, Modifier.fillMaxSize(), showTitleFallback = false)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.35f),
                        0.45f to Color.Black.copy(alpha = 0.25f),
                        1.0f to Color.Black.copy(alpha = 0.88f),
                    ),
                ),
            )
        } else if (!channel.logoURL.isNullOrBlank()) {
            AsyncImage(
                model = channel.logoURL,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 26.dp)
                    .size(width = 104.dp, height = 56.dp),
            )
        }

        CinemaBadge(
            text = "LIVE",
            background = palette.live,
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
        )

        if (!program?.iconURL.isNullOrBlank() && !channel.logoURL.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xAA0C0C12),
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(42.dp, 28.dp),
            ) {
                AsyncImage(channel.logoURL, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.padding(4.dp))
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = program?.title ?: channel.displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val detail = if (program != null) {
                val leftSeconds = (program.end.epochSecond - now.epochSecond).coerceAtLeast(0).toDouble()
                "${channel.displayName} · ${formatTimeLeft(leftSeconds)}"
            } else {
                channel.number?.let { "Channel $it" } ?: "Live broadcast"
            }
            Text(detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (program != null) {
                Spacer(Modifier.height(2.dp))
                ArtworkProgressBar(progress = program.progress(now).toFloat(), color = Color.White)
            }
        }
    }
}

/** Long-press action sheet for any movie or show card. */
@Composable
fun TitleActionSheet(
    title: String,
    isSeries: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onOpenDetail: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCopyTitle: () -> Unit,
    onDismiss: () -> Unit,
) {
    ActionSheet(
        title = title,
        actions = listOf(
            SheetAction("Play", Icons.Filled.PlayArrow, onPlay),
            SheetAction(if (isSeries) "Go to show" else "Go to movie", Icons.Filled.Info, onOpenDetail),
            SheetAction(
                if (isFavorite) "Remove from favorites" else "Add to favorites",
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                onToggleFavorite,
            ),
            SheetAction("Copy title", Icons.Filled.ContentCopy, onCopyTitle),
        ),
        onDismiss = onDismiss,
    )
}
