package app.tuner.mobile.ui.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import app.tuner.core.audio.SleepTimer
import app.tuner.core.audio.SleepTimerOption
import app.tuner.mobile.app
import app.tuner.mobile.ui.clock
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

/** The controls over the picture (PLY-10, PLY-11): close, options and favourite on top; transport; title and timeline. */
@Composable
internal fun PlayerControls(
    playback: PlaybackController,
    landscape: Boolean,
    aspect: VideoAspect,
    onAspect: (VideoAspect) -> Unit,
    onClose: () -> Unit,
    onRotate: () -> Unit,
    onSkip: (Int) -> Unit,
    onTouch: () -> Unit,
    onHold: (Boolean) -> Unit,
) {
    val app = LocalContext.current.app
    val item = playback.item
    val live = item as? PlaybackItem.Live
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).safeDrawingPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ControlButton(Icons.Filled.Close, "Close player", onClose)
                Spacer(Modifier.weight(1f))
                MoreMenu(playback, aspect, onAspect, onHold)
                live?.let {
                    // The item isn't replaced when its favourite state changes, so the star keeps its own.
                    var favorite by remember(it.channel.id) { mutableStateOf(it.channel.isFavorite) }
                    ControlButton(if (favorite) Icons.Filled.Star else Icons.Outlined.StarOutline, if (favorite) "Remove from favorites" else "Add to favorites", {
                        onTouch()
                        favorite = !favorite
                        val on = favorite
                        app.scope.launch { app.library.setFavorite(it.channel.id, on) }
                    })
                }
            }

            Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(28.dp), Alignment.CenterVertically) {
                if (live != null) ControlButton(Icons.Filled.SkipPrevious, "Previous channel", { onTouch(); playback.zap(-1) }, 40.dp)
                else ControlButton(Icons.Filled.Replay10, "Back 10 seconds", { onTouch(); onSkip(-10) }, 40.dp)
                Box(Modifier.size(80.dp), Alignment.Center) {
                    if (playback.buffering) CircularProgressIndicator(Modifier.size(72.dp), color = Color.White, strokeWidth = 3.dp)
                    ControlButton(if (playback.playWhenReady) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playback.playWhenReady) "Pause" else "Play",
                        { onTouch(); playback.togglePlay() }, 56.dp)
                }
                if (live != null) ControlButton(Icons.Filled.SkipNext, "Next channel", { onTouch(); playback.zap(1) }, 40.dp)
                else ControlButton(Icons.Filled.Forward10, "Forward 10 seconds", { onTouch(); onSkip(10) }, 40.dp)
            }

            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 8.dp), Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        item.subtitle?.let { Text(it, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    if (live == null) SpeedMenu(playback, onHold)
                    TracksMenu(playback, onHold)
                    ControlButton(if (landscape) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, if (landscape) "Portrait" else "Full screen", onRotate)
                }
                if (live != null) LiveLine(playback) else Timeline(playback, onHold)
            }
        }
    }
}

@Composable
private fun ControlButton(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp = 24.dp) {
    IconButton(onClick, Modifier.size(maxOf(48.dp, size + 16.dp))) { Icon(icon, label, Modifier.size(size)) }
}

/** What's on now with its progress, and what's next. */
@Composable
private fun LiveLine(playback: PlaybackController) {
    val now = playback.liveNow
    val next = playback.liveNext
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(6.dp)) {
        now?.let {
            Text(it.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Text(clock(it.start), style = MaterialTheme.typography.labelMedium)
                // The position moves twice a second, which also keeps this bar current.
                LinearProgressIndicator(progress = { playback.position; it.progress(Instant.now()).toFloat() }, modifier = Modifier.weight(1f),
                    color = Color.White, trackColor = Color.White.copy(alpha = 0.3f), drawStopIndicator = {})
                Text(clock(it.end), style = MaterialTheme.typography.labelMedium)
            }
        }
        next?.let {
            Text("Next · ${clock(it.start)}  ${it.title}", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Timeline(playback: PlaybackController, onHold: (Boolean) -> Unit) {
    // Null while the bar follows playback; the finger's position while it's dragged (playback jumps on release).
    var dragging by remember { mutableStateOf(false) }
    var target by remember { mutableFloatStateOf(0f) }
    val duration = playback.duration
    val shown = if (dragging) target.toDouble() else playback.position
    DisposableEffect(Unit) { onDispose { onHold(false) } }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(playerTime(shown), style = MaterialTheme.typography.labelMedium)
        Slider(
            value = shown.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
            onValueChange = { if (!dragging) { dragging = true; onHold(true) }; target = it },
            onValueChangeFinished = { playback.seek(target.toDouble()); dragging = false; onHold(false) },
            valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
            enabled = duration > 0,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Position" },
        )
        Text(if (duration > 0) "-" + playerTime(duration - shown) else "–", style = MaterialTheme.typography.labelMedium)
    }
}

/** A button with a menu; the controls stay up while it's open. */
@Composable
private fun MenuButton(icon: ImageVector, label: String, onHold: (Boolean) -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun set(value: Boolean) { open = value; onHold(value) }
    DisposableEffect(Unit) { onDispose { if (open) onHold(false) } }
    Box {
        ControlButton(icon, label, { set(true) })
        DropdownMenu(open, onDismissRequest = { set(false) }, modifier = Modifier.widthIn(min = 200.dp)) { content { set(false) } }
    }
}

@Composable
private fun Choice(title: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(title) }, onClick = onClick, trailingIcon = { if (selected) Icon(Icons.Filled.Check, "Selected") })
}

@Composable
private fun Heading(title: String) {
    Text(title, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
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

/** Picture size and the sleep timer (PLY-14). */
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
        // Without a guide there's no end to wait for, and the timer would never fire (canStopAtEnd on the iPhone).
        val live = playback.item is PlaybackItem.Live
        if (!live || playback.liveNow != null) Choice(if (live) "When this programme ends" else "When this ends", timer == SleepTimerOption.EndOfItem) {
            playback.setSleepTimer(SleepTimerOption.EndOfItem); close()
        }
    }
}
