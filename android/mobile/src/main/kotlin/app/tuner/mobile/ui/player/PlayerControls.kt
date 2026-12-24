package app.tuner.mobile.ui.player

import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import app.tuner.core.audio.SleepTimer
import app.tuner.core.audio.SleepTimerOption
import app.tuner.mobile.app
import app.tuner.mobile.ui.AntennaPalette
import app.tuner.mobile.ui.ArtworkProgressBar
import app.tuner.mobile.ui.CinemaBadge
import app.tuner.mobile.ui.CinemaEaseOut
import app.tuner.mobile.ui.cinemaPressScale
import app.tuner.mobile.ui.clock
import app.tuner.mobile.ui.formatTimeLeft
import app.tuner.player.PlaybackController
import app.tuner.player.PlaybackItem
import app.tuner.player.VideoAspect
import app.tuner.player.selectTrack
import app.tuner.player.subtitlesOff
import app.tuner.player.trackChoices
import kotlinx.coroutines.launch
import java.time.Instant

private val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

internal fun playerTime(seconds: Double): String {
    val s = seconds.toLong().coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/**
 * Cinema player controls (PLY-10, PLY-11): clean top/bottom gradient scrims (leaving the center video bright),
 * dark translucent pills with hairline borders (zero fake glass sheen), bold center transport, LIVE / CATCH-UP
 * badges, and Episodes pill for series.
 */
@Composable
internal fun PlayerControls(
    playback: PlaybackController,
    landscape: Boolean,
    aspect: VideoAspect,
    onAspect: (VideoAspect) -> Unit,
    onClose: () -> Unit,
    onRotate: () -> Unit,
    onSkip: (Int) -> Unit,
    onOpenEpisodes: (() -> Unit)?,
    onTouch: () -> Unit,
    onHold: (Boolean) -> Unit,
) {
    val app = LocalContext.current.app
    val palette = AntennaPalette.colors
    val item = playback.item
    val live = item as? PlaybackItem.Live
    val catchup = item as? PlaybackItem.Catchup

    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(Modifier.fillMaxSize()) {
            // Top and bottom gradient scrims keep the center video unobstructed.
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.78f),
                            0.26f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            )

            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PillIconButton(Icons.Filled.Close, "Close player", onClose)
                    Spacer(Modifier.weight(1f))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0x9912121A),
                        border = BorderStroke(0.75.dp, Color(0x28FFFFFF)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MoreMenu(playback, aspect, onAspect, onHold)
                            live?.let {
                                var favorite by remember(it.channel.id) { mutableStateOf(it.channel.isFavorite) }
                                IconButton(
                                    onClick = {
                                        onTouch()
                                        favorite = !favorite
                                        val on = favorite
                                        app.scope.launch { app.library.setFavorite(it.channel.id, on) }
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        if (favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        if (favorite) "Remove from favorites" else "Add to favorites",
                                        tint = if (favorite) palette.accent else Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Center transport
                val transportScale = remember { Animatable(0.92f) }
                LaunchedEffect(Unit) { transportScale.animateTo(1f, tween(200, easing = CinemaEaseOut)) }
                Row(
                    Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { scaleX = transportScale.value; scaleY = transportScale.value },
                    Arrangement.spacedBy(28.dp),
                    Alignment.CenterVertically,
                ) {
                    if (live != null) {
                        PillIconButton(Icons.Filled.SkipPrevious, "Previous channel", { onTouch(); playback.zap(-1) }, containerSize = 54.dp, iconSize = 28.dp)
                    } else {
                        PillIconButton(Icons.Filled.Replay10, "Back 10 seconds", { onTouch(); onSkip(-10) }, containerSize = 54.dp, iconSize = 28.dp)
                    }
                    val playInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { onTouch(); playback.togglePlay() },
                        interactionSource = playInteraction,
                        shape = CircleShape,
                        color = Color(0xB812121A),
                        border = BorderStroke(1.dp, Color(0x36FFFFFF)),
                        modifier = Modifier.size(76.dp).cinemaPressScale(playInteraction, pressedScale = 0.92f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (playback.buffering) {
                                CircularProgressIndicator(Modifier.size(66.dp), color = Color.White, strokeWidth = 2.5.dp)
                            }
                            Icon(
                                if (playback.playWhenReady) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (playback.playWhenReady) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                    if (live != null) {
                        PillIconButton(Icons.Filled.SkipNext, "Next channel", { onTouch(); playback.zap(1) }, containerSize = 54.dp, iconSize = 28.dp)
                    } else {
                        PillIconButton(Icons.Filled.Forward10, "Forward 10 seconds", { onTouch(); onSkip(10) }, containerSize = 54.dp, iconSize = 28.dp)
                    }
                }

                // Bottom info + controls capsule + timeline
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (live != null) CinemaBadge("LIVE", palette.live)
                                else if (catchup != null) CinemaBadge("CATCH-UP", palette.accent, palette.onAccent)
                                Text(item.title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            item.subtitle?.let {
                                Text(it, color = Color.White.copy(alpha = 0.76f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x9912121A),
                            border = BorderStroke(0.75.dp, Color(0x28FFFFFF)),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (live == null) SpeedMenu(playback, onHold)
                                TracksMenu(playback, onHold)
                                IconButton(onClick = onRotate, modifier = Modifier.size(42.dp)) {
                                    Icon(
                                        if (landscape) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                        if (landscape) "Portrait" else "Full screen",
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (live != null) LiveLine(playback) else Timeline(playback, onHold)

                    if (onOpenEpisodes != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                onClick = onOpenEpisodes,
                                shape = RoundedCornerShape(50),
                                color = Color(0x9912121A),
                                border = BorderStroke(0.75.dp, Color(0x28FFFFFF)),
                            ) {
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Filled.ViewList, null, modifier = Modifier.size(16.dp))
                                    Text("Episodes", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PillIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    containerSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        color = Color(0x9912121A),
        border = BorderStroke(0.75.dp, Color(0x28FFFFFF)),
        modifier = Modifier.size(containerSize).cinemaPressScale(interaction, pressedScale = 0.90f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
private fun LiveLine(playback: PlaybackController) {
    val now = playback.liveNow
    val next = playback.liveNext
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        now?.let { prog ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(prog.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                val leftSec = (prog.end.epochSecond - Instant.now().epochSecond).coerceAtLeast(0).toDouble()
                Text(formatTimeLeft(leftSec), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Text(clock(prog.start), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
                // Reading playback.position re-evaluates progress twice a second.
                ArtworkProgressBar(
                    progress = run { playback.position; prog.progress(Instant.now()).toFloat() },
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                Text(clock(prog.end), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
            }
        }
        next?.let {
            Text("Next · ${clock(it.start)}  ${it.title}", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Timeline(playback: PlaybackController, onHold: (Boolean) -> Unit) {
    val palette = AntennaPalette.colors
    var dragging by remember { mutableStateOf(false) }
    var target by remember { mutableFloatStateOf(0f) }
    val duration = playback.duration
    val shown = if (dragging) target.toDouble() else playback.position
    DisposableEffect(Unit) { onDispose { onHold(false) } }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(playerTime(shown), style = MaterialTheme.typography.labelMedium, color = Color.White)
        Slider(
            value = shown.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
            onValueChange = { if (!dragging) { dragging = true; onHold(true) }; target = it },
            onValueChangeFinished = { playback.seek(target.toDouble()); dragging = false; onHold(false) },
            valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
            enabled = duration > 0,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = palette.accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            ),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Position" },
        )
        Text(if (duration > 0) "-" + playerTime(duration - shown) else "–", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.80f))
    }
}

@Composable
private fun MenuButton(icon: ImageVector, label: String, onHold: (Boolean) -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun set(value: Boolean) { open = value; onHold(value) }
    DisposableEffect(Unit) { onDispose { if (open) onHold(false) } }
    Box {
        IconButton(onClick = { set(true) }, modifier = Modifier.size(42.dp)) {
            Icon(icon, label, modifier = Modifier.size(21.dp))
        }
        DropdownMenu(open, onDismissRequest = { set(false) }, modifier = Modifier.widthIn(min = 200.dp)) { content { set(false) } }
    }
}

@Composable
private fun Choice(title: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(title) }, onClick = onClick, trailingIcon = { if (selected) Icon(Icons.Filled.Check, "Selected") })
}

@Composable
private fun Heading(title: String) {
    Text(title, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = AntennaPalette.colors.accent, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun SpeedMenu(playback: PlaybackController, onHold: (Boolean) -> Unit) {
    var speed by remember { mutableFloatStateOf(playback.player.playbackParameters.speed) }
    MenuButton(Icons.Filled.Speed, "Playback speed", onHold) { close ->
        speeds.forEach { s -> Choice("${s.toString().removeSuffix(".0")}×", s == speed) { speed = s; playback.player.setPlaybackSpeed(s); close() } }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TracksMenu(playback: PlaybackController, onHold: (Boolean) -> Unit) {
    MenuButton(Icons.Filled.Subtitles, "Audio and subtitles", onHold) { close ->
        val audio = trackChoices(playback.tracks, C.TRACK_TYPE_AUDIO)
        val subtitles = trackChoices(playback.tracks, C.TRACK_TYPE_TEXT)
        if (audio.isNotEmpty()) {
            Heading("Audio")
            audio.forEach { t -> Choice(t.label, t.selected) { playback.player.selectTrack(t); close() } }
            HorizontalDivider()
        }
        Heading("Subtitles")
        Choice("Off", subtitles.none { it.selected }) { playback.player.subtitlesOff(); close() }
        subtitles.forEach { t -> Choice(t.label, t.selected) { playback.player.selectTrack(t); close() } }
    }
}

@Composable
private fun MoreMenu(playback: PlaybackController, aspect: VideoAspect, onAspect: (VideoAspect) -> Unit, onHold: (Boolean) -> Unit) {
    MenuButton(Icons.Filled.MoreVert, "More", onHold) { close ->
        Heading("Aspect ratio")
        VideoAspect.entries.forEach { a -> Choice(a.title, a == aspect) { onAspect(a); close() } }
        HorizontalDivider()
        Heading("Sleep timer" + (playback.sleepRemaining?.let { " · ${SleepTimer.label(it)} left" } ?: ""))
        val timer = playback.sleep?.option
        Choice("Off", timer == null) { playback.setSleepTimer(null); close() }
        SleepTimerOption.presets.forEach { o -> Choice("${(o as SleepTimerOption.Minutes).minutes} minutes", timer == o) { playback.setSleepTimer(o); close() } }
        val live = playback.item is PlaybackItem.Live
        if (!live || playback.liveNow != null) {
            Choice(if (live) "When this programme ends" else "When this ends", timer == SleepTimerOption.EndOfItem) {
                playback.setSleepTimer(SleepTimerOption.EndOfItem); close()
            }
        }
    }
}
