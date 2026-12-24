package app.tuner.mobile.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import app.tuner.core.models.EpisodeNavigation
import app.tuner.core.skip.SkipSegment
import app.tuner.mobile.app
import app.tuner.mobile.ui.AntennaPalette
import app.tuner.mobile.ui.ArtworkImage
import app.tuner.mobile.ui.CinemaBadge
import app.tuner.mobile.ui.CinemaChip
import app.tuner.mobile.ui.CinemaEaseOut
import app.tuner.mobile.ui.CinemaPrimaryButton
import app.tuner.mobile.ui.cinemaSpring
import app.tuner.mobile.ui.formatDuration
import app.tuner.player.PlaybackController
import app.tuner.player.PlaybackItem
import app.tuner.player.VideoAspect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CONTROLS_MS = 3000L

/**
 * Full-screen touch player (PLY-10…PLY-43) over the shared `PlaybackController` with gradient scrims, channel zap
 * banner, Up Next countdown card, and an in-player Episodes drawer.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(initial: PlaybackItem, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val activity = context as Activity
    val palette = AntennaPalette.colors
    val scope = rememberCoroutineScope()
    var controls by remember { mutableStateOf(true) }
    val playback = remember {
        PlaybackController(context, app, scope, initial, handheld = true, onPaused = { controls = true }, onClose = onClose)
    }
    val live = playback.item is PlaybackItem.Live
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var aspect by remember { mutableStateOf(VideoAspect.FIT) }
    var touches by remember { mutableIntStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    var episodesOpen by remember { mutableStateOf(false) }
    var cancelledUpNextFor by remember { mutableStateOf<String?>(null) }
    var zapBanner by remember { mutableStateOf<PlaybackItem.Live?>(null) }
    var lastLiveId by remember { mutableStateOf((initial as? PlaybackItem.Live)?.channel?.id) }
    val drag = remember { Animatable(0f) }
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(260, easing = CinemaEaseOut)) }

    fun rotate(toLandscape: Boolean) {
        activity.requestedOrientation = if (toLandscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    LaunchedEffect(Unit) { playback.run() }
    LaunchedEffect(playback.item) {
        val currentLive = playback.item as? PlaybackItem.Live
        if (currentLive != null && currentLive.channel.id != lastLiveId) {
            lastLiveId = currentLive.channel.id
            zapBanner = currentLive
            delay(3000)
            if (zapBanner?.channel?.id == currentLive.channel.id) zapBanner = null
        }
    }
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
    LaunchedEffect(controls, touches, holding, episodesOpen, playback.playWhenReady, playback.message) {
        if (controls && !holding && !episodesOpen && playback.playWhenReady && playback.message == null) {
            delay(CONTROLS_MS)
            controls = false
        }
    }
    LaunchedEffect(playback.status) {
        if (playback.status != null && playback.item !is PlaybackItem.Live) { delay(3000); playback.dismissStatus() }
    }
    BackHandler {
        when {
            episodesOpen -> episodesOpen = false
            landscape -> rotate(false)
            else -> playback.close()
        }
    }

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

    val dragProgress = (drag.value / 700f).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (1f - dragProgress * 0.6f) * entrance.value))
            .graphicsLayer {
                val enterScale = 0.95f + 0.05f * entrance.value
                val dragScale = 1f - dragProgress * 0.12f
                scaleX = enterScale * dragScale
                scaleY = enterScale * dragScale
                alpha = entrance.value
                translationY = (1f - entrance.value) * 36.dp.toPx() + drag.value
            }
            .clip(RoundedCornerShape((dragProgress * 26f).dp))
            .background(Color.Black)
            .pointerInput(landscape, episodesOpen) {
                if (episodesOpen) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = {
                        val moved = drag.value
                        scope.launch {
                            when {
                                moved > size.height / 4f && landscape -> { drag.animateTo(0f, cinemaSpring(0.80f, 420f)); rotate(false) }
                                moved > size.height / 4f -> { drag.animateTo(size.height.toFloat(), tween(220, easing = CinemaEaseOut)); playback.close() }
                                moved < -size.height / 12f && !landscape -> { drag.animateTo(0f, cinemaSpring(0.80f, 420f)); rotate(true) }
                                else -> drag.animateTo(0f, cinemaSpring(0.80f, 420f))
                            }
                        }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f, cinemaSpring(0.80f, 420f)) } },
                ) { _, amount -> scope.launch { drag.snapTo((drag.value + amount).coerceAtLeast(-size.height / 10f)) } }
            }
            .pointerInput(live, episodesOpen) {
                var lastTap = 0L
                var lastSide = 0
                detectTapGestures { at ->
                    if (episodesOpen) { episodesOpen = false; return@detectTapGestures }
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

        if (seekSide != 0) {
            Box(
                Modifier.align(if (seekSide < 0) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.35f)
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp)),
                Alignment.Center,
            ) {
                Text(if (seekSide < 0) "«  ${seekTotal}s" else "${seekTotal}s  »", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }

        val message = playback.message
        AnimatedVisibility(
            visible = controls && message == null,
            enter = fadeIn(tween(180, easing = CinemaEaseOut)),
            exit = fadeOut(tween(220)),
        ) {
            PlayerControls(
                playback = playback,
                landscape = landscape,
                aspect = aspect,
                onAspect = { aspect = it },
                onClose = playback::close,
                onRotate = { rotate(!landscape) },
                onSkip = { skip(it) },
                onOpenEpisodes = if (playback.item is PlaybackItem.EpisodeItem) ({ episodesOpen = true; touches++ }) else null,
                onTouch = { touches++ },
                onHold = { holding = it },
            )
        }
        if (playback.buffering && message == null && !controls) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White, strokeWidth = 3.dp)
        }

        // Channel zap banner (PLY-52)
        AnimatedVisibility(zapBanner != null && !controls && message == null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(20.dp)) {
            zapBanner?.let { ch ->
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xCC12121A), border = BorderStroke(0.75.dp, Color(0x28FFFFFF))) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CinemaBadge("LIVE", palette.live)
                        Column {
                            Text(ch.channel.displayName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            ch.channel.number?.let { Text("Channel $it", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f)) }
                        }
                    }
                }
            }
        }

        playback.status?.let {
            Surface(
                Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 60.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xD912121A),
                border = BorderStroke(0.75.dp, Color(0x28FFFFFF)),
            ) {
                Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }

        // Up Next countdown card (PLY-42)
        val epItem = playback.item as? PlaybackItem.EpisodeItem
        val countdown = playback.upNext
        val nextEp = remember(epItem) {
            epItem?.let { EpisodeNavigation.neighbor(it.episode.id, it.episodes, 1) }
        }
        if (epItem != null && countdown != null && nextEp != null && cancelledUpNextFor != epItem.episode.id && message == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .safeDrawingPadding()
                    .padding(end = 20.dp, bottom = if (controls) 136.dp else 28.dp)
                    .widthIn(max = 280.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xEB13131A),
                border = BorderStroke(0.75.dp, Color(0x2EFFFFFF)),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("UP NEXT · ${countdown}S", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    Text("S${nextEp.season}, E${nextEp.number} · ${nextEp.title}", style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CinemaPrimaryButton("Play now", onClick = { playback.nextEpisode(1, completedCurrent = true) })
                        TextButton(onClick = { cancelledUpNextFor = epItem.episode.id }) { Text("Cancel", color = Color.White.copy(alpha = 0.78f)) }
                    }
                }
            }
        } else {
            // Skip Intro / Recap / Credits button (PLY-43)
            playback.skipPrompt?.takeIf { it.isFresh || controls }?.let { prompt ->
                Surface(
                    onClick = playback::skipSegment,
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    contentColor = Color(0xFF0A0A0E),
                    modifier = Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(end = 24.dp, bottom = if (controls) 128.dp else 28.dp),
                ) {
                    Text(
                        when (prompt.segment.kind) {
                            SkipSegment.Kind.CREDITS -> "Skip credits"
                            SkipSegment.Kind.RECAP -> "Skip recap"
                            else -> "Skip intro"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                    )
                }
            }
        }

        message?.let {
            Surface(
                Modifier.align(Alignment.Center).padding(24.dp),
                shape = RoundedCornerShape(20.dp),
                color = palette.surface1,
                border = BorderStroke(0.75.dp, palette.hairline),
            ) {
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    Text(playback.item.title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary, textAlign = TextAlign.Center)
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary, textAlign = TextAlign.Center)
                    CinemaPrimaryButton("Try again", onClick = playback::retry)
                    TextButton(onClick = playback::close) { Text("Close", color = palette.inkSecondary) }
                }
            }
        }
    }

    if (episodesOpen && playback.item is PlaybackItem.EpisodeItem) {
        val current = playback.item as PlaybackItem.EpisodeItem
        PlayerEpisodesSheet(
            current = current,
            onPick = { ep ->
                episodesOpen = false
                playback.switchTo(current.copy(episode = ep, startAt = null))
            },
            onDismiss = { episodesOpen = false },
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerEpisodesSheet(
    current: PlaybackItem.EpisodeItem,
    onPick: (app.tuner.core.models.Episode) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = AntennaPalette.colors
    val seasons = remember(current.episodes) {
        current.episodes.map { it.season }.distinct().sortedWith(compareBy { if (it == 0) Int.MAX_VALUE else it })
    }
    var season by remember(current.episode.season) { mutableIntStateOf(current.episode.season) }
    val list = remember(current.episodes, season) { current.episodes.filter { it.season == season }.sortedBy { it.number } }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface1, contentColor = palette.inkPrimary) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(current.series.name, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (seasons.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasons, key = { it }) { s ->
                        CinemaChip(if (s == 0) "Specials" else "Season $s", s == season, onClick = { season = s })
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline, modifier = Modifier.padding(top = 10.dp))
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list, key = { it.id }) { ep ->
                val active = ep.id == current.episode.id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) palette.surface2 else Color.Transparent,
                    border = if (active) BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)) else null,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(ep) },
                ) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(
                            urls = listOf(ep.imageURL, current.series.backdropURL, current.series.coverURL),
                            title = "E${ep.number}",
                            modifier = Modifier.width(104.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "E${ep.number} · ${ep.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) palette.accent else palette.inkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ep.durationSeconds?.takeIf { it > 0 }?.let {
                                Text(formatDuration(it), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
