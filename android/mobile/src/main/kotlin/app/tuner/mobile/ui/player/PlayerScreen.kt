package app.tuner.mobile.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import app.tuner.core.skip.SkipSegment
import app.tuner.mobile.app
import app.tuner.player.PlaybackController
import app.tuner.player.PlaybackItem
import app.tuner.player.VideoAspect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How long the controls stay up while playing (PLY-12). */
private const val CONTROLS_MS = 3000L

/**
 * The full-screen touch player, laid out as the iPhone's (PLY-10…PLY-30) over the shared `PlaybackController`. Tap for
 * the controls, double tap a side for ±10 s, swipe down to leave, swipe up or the button for landscape. The phone's own
 * rotation is followed while it's open; closing goes back to portrait.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(initial: PlaybackItem, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val activity = context as Activity
    val scope = rememberCoroutineScope()
    var controls by remember { mutableStateOf(true) }
    val playback = remember {
        PlaybackController(context, app, scope, initial, handheld = true, onPaused = { controls = true }, onClose = onClose)
    }
    val live = playback.item is PlaybackItem.Live
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var aspect by remember { mutableStateOf(VideoAspect.FIT) }
    /** Bumped by every touch of a control: the controls' countdown starts over. */
    var touches by remember { mutableIntStateOf(0) }
    /** A menu or the scrubber is in use: the controls stay. */
    var holding by remember { mutableStateOf(false) }
    val drag = remember { Animatable(0f) }

    fun rotate(toLandscape: Boolean) {
        // Works with the phone's rotation lock on too (PLY-30): it asks for the orientation instead of following the sensor.
        activity.requestedOrientation = if (toLandscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    LaunchedEffect(Unit) { playback.run() }
    DisposableEffect(Unit) {
        val window = activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER
        onDispose {
            playback.release()
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            bars.show(WindowInsetsCompat.Type.systemBars())
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    LifecycleStartEffect(Unit) {
        playback.enterForeground()
        onStopOrDispose { playback.enterBackground() }
    }
    LaunchedEffect(controls, touches, holding, playback.playWhenReady, playback.message) {
        if (controls && !holding && playback.playWhenReady && playback.message == null) { delay(CONTROLS_MS); controls = false }
    }
    // Live notices clear when playback resumes; the others go by themselves.
    LaunchedEffect(playback.status) {
        if (playback.status != null && playback.item !is PlaybackItem.Live) { delay(3000); playback.dismissStatus() }
    }
    BackHandler { if (landscape) rotate(false) else playback.close() }

    // Double taps on the sides add up while they keep coming (PLY-20).
    var seekSide by remember { mutableIntStateOf(0) }
    var seekTotal by remember { mutableIntStateOf(0) }
    LaunchedEffect(seekSide, seekTotal) { if (seekSide != 0) { delay(700); seekSide = 0; seekTotal = 0 } }
    fun skip(seconds: Int) {
        if (playback.duration <= 0) return
        playback.seek((playback.player.currentPosition / 1000.0 + seconds).coerceIn(0.0, playback.duration - 1))
    }
    fun sideTap(side: Int) {
        if (side != seekSide) seekTotal = 0
        seekSide = side
        seekTotal += 10
        skip(side * 10)
    }

    Box(
        Modifier.fillMaxSize().offset { IntOffset(0, drag.value.roundToInt()) }.background(Color.Black)
            .pointerInput(landscape) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        val moved = drag.value
                        scope.launch {
                            when {
                                moved > size.height / 4f && landscape -> { drag.snapTo(0f); rotate(false) }
                                moved > size.height / 4f -> { drag.animateTo(size.height.toFloat()); playback.close() }
                                moved < -size.height / 12f && !landscape -> { drag.snapTo(0f); rotate(true) }
                                else -> drag.animateTo(0f)
                            }
                        }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f) } },
                ) { _, amount -> scope.launch { drag.snapTo((drag.value + amount).coerceAtLeast(-size.height / 10f)) } }
            }
            .pointerInput(live) {
                // One side's second tap seeks; the middle answers at once. Live TV has nothing to seek, so neither waits.
                var lastTap = 0L
                var lastSide = 0
                detectTapGestures { at ->
                    val side = if (at.x < size.width / 3f) -1 else if (at.x > size.width * 2 / 3f) 1 else 0
                    val time = System.currentTimeMillis()
                    val again = !live && side != 0 && ((side == lastSide && time - lastTap < 350) || side == seekSide)
                    lastTap = time
                    lastSide = side
                    if (again) { controls = false; sideTap(side) } else controls = !controls
                }
            },
    ) {
        AndroidView(
            factory = { PlayerView(it).apply { useController = false; player = playback.player; setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER) } },
            update = { it.resizeMode = aspect.resizeMode },
            modifier = aspect.frameRatio?.let {
                Modifier.align(Alignment.Center).then(if (landscape) Modifier.fillMaxHeight().aspectRatio(it, true) else Modifier.fillMaxWidth().aspectRatio(it))
            } ?: Modifier.fillMaxSize(),
        )

        if (seekSide != 0) Box(
            Modifier.align(if (seekSide < 0) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.35f)
                .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)),
            Alignment.Center,
        ) { Text(if (seekSide < 0) "«  $seekTotal seconds" else "$seekTotal seconds  »", color = Color.White, style = MaterialTheme.typography.titleMedium) }

        val message = playback.message
        AnimatedVisibility(controls && message == null, enter = fadeIn(), exit = fadeOut()) {
            PlayerControls(
                playback, landscape, aspect,
                onAspect = { aspect = it },
                onClose = playback::close,
                onRotate = { rotate(!landscape) },
                onSkip = { skip(it) },
                onTouch = { touches++ },
                onHold = { holding = it },
            )
        }
        // While the controls are up, their play button carries the spinner.
        if (playback.buffering && message == null && !controls) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)

        playback.status?.let {
            Surface(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 56.dp), RoundedCornerShape(50), Color.Black.copy(alpha = 0.7f), Color.White) {
                Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
        // For a few seconds after an intro starts, then only with the controls (PLY-43).
        playback.skipPrompt?.takeIf { it.isFresh || controls }?.let { prompt ->
            Button(onClick = playback::skipSegment, modifier = Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(end = 24.dp, bottom = 120.dp)) {
                Text(when (prompt.segment.kind) { SkipSegment.Kind.CREDITS -> "Skip credits"; SkipSegment.Kind.RECAP -> "Skip recap"; else -> "Skip intro" })
            }
        }
        message?.let {
            Surface(Modifier.align(Alignment.Center).padding(24.dp), MaterialTheme.shapes.large, Color(0xFF1C1C20), Color.White) {
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    Text(playback.item.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Text(it, textAlign = TextAlign.Center)
                    Button(onClick = playback::retry) { Text("Try again") }
                    TextButton(onClick = playback::close) { Text("Close", color = Color.White) }
                }
            }
        }
    }
}
