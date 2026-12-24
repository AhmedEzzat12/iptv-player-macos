package app.tuner.tv.ui.player

import androidx.compose.ui.focus.FocusDirection
import app.tuner.tv.integration.WatchNext
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import app.tuner.core.skip.SkipSegment
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import app.tuner.core.models.EpisodeNavigation
import app.tuner.tv.app
import app.tuner.tv.designsystem.MarqueeDarkColors
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeNotice
import app.tuner.tv.designsystem.MarqueeShapes
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.marqueeGlass
import app.tuner.player.PlaybackController
import app.tuner.player.PlaybackItem
import app.tuner.player.VideoAspect
import app.tuner.player.selectTrack
import app.tuner.player.subtitlesOff
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen player (appendix C): the remote's keys and the TV controls over a `PlaybackController`, which does the
 * playing (streams, watchdog, resume, Up Next, skip segments). ±10 s seeks, channel up/down, the options panel.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(initial: PlaybackItem, onClose: () -> Unit, onGoToShow: (String) -> Unit = {}) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    var chromeVisible by remember { mutableStateOf(true) }
    val playback = remember {
        PlaybackController(context, app, scope, initial, onPaused = { chromeVisible = true }, onClose = onClose)
    }
    val item = playback.item
    val message = playback.message
    val status = playback.status
    val upNext = playback.upNext
    val skipPrompt = playback.skipPrompt
    val player = playback.player
    var lastInput by remember { mutableIntStateOf(0) }
    // Options panel (audio, subtitles, picture, sleep timer).
    var optionsOpen by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var backClosedPanel by remember { mutableStateOf(false) }
    /** The live channel's favourite state, changed from the options panel (the item itself isn't replaced). */
    var favorite by remember((item as? PlaybackItem.Live)?.channel?.id) { mutableStateOf((item as? PlaybackItem.Live)?.channel?.isFavorite == true) }
    var aspect by remember { mutableStateOf(VideoAspect.FIT) }
    // Seeking: Left/Right move a scrub target; playback jumps there when the keys pause (Apple TV style).
    var scrubTo by remember { mutableStateOf<Double?>(null) }
    var scrubInput by remember { mutableIntStateOf(0) }
    var flash by remember { mutableStateOf<Boolean?>(null) }
    var flashKey by remember { mutableIntStateOf(0) }
    // OK acts on release, so holding it only opens the options (and doesn't first pause or skip).
    var okLongPressed by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    fun zap(offset: Int) {
        if (playback.item !is PlaybackItem.Live) return
        playback.zap(offset)
        chromeVisible = true
        lastInput++
    }

    DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            playback.release()
            // Google TV's Continue watching row follows what was just watched (after the last progress save).
            app.scope.launch { delay(1500); WatchNext.sync(app) }
        }
    }

    LaunchedEffect(Unit) { playback.run() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    // Chrome auto-hides after 5 s while playing.
    LaunchedEffect(lastInput, chromeVisible, playback.playWhenReady) {
        if (chromeVisible) {
            delay(5000)
            if (player.isPlaying) chromeVisible = false
        }
    }

    fun commitScrub() {
        val to = scrubTo ?: return
        scrubTo = null
        playback.seek(to)
    }

    /** One scrub step; holding the key speeds up from 10 s to 30 s to 60 s steps. */
    fun scrub(direction: Int, repeat: Int, base: Long = 10) {
        val step = when { repeat < 5 -> base; repeat < 15 -> base * 3; else -> base * 6 }
        val from = scrubTo ?: playback.position
        val max = if (playback.duration > 0) playback.duration - 1 else Double.MAX_VALUE
        scrubTo = (from + direction * step).coerceIn(0.0, max)
        chromeVisible = true
        scrubInput++
    }

    LaunchedEffect(scrubInput) {
        if (scrubTo != null) { delay(700); commitScrub() }
    }

    fun togglePlay() {
        playback.togglePlay()
        flash = player.playWhenReady
        flashKey++
    }

    LaunchedEffect(flashKey) {
        if (flash != null) { delay(650); flash = null }
    }

    // A notice on a movie or episode ("Skipped intro") goes away by itself; live notices clear when playback resumes.
    LaunchedEffect(status) {
        if (status != null && playback.item !is PlaybackItem.Live) { delay(3000); playback.dismissStatus() }
    }

    fun okPressed() {
        lastInput++
        val live = playback.item is PlaybackItem.Live
        val prompt = playback.skipPrompt
        // Skip only when the button is on screen (it shows for a few seconds, then only with the controls).
        if (prompt != null && prompt.isFresh && !chromeVisible && playback.upNext == null) {
            playback.skipSegment()
            return
        }
        when {
            scrubTo != null -> commitScrub()
            playback.upNext != null -> playback.nextEpisode(1, completedCurrent = true)
            // One press pauses (and shows the controls), as on the Apple TV; it took two (the first only showed them).
            !live -> togglePlay()
        }
        chromeVisible = !chromeVisible || !player.playWhenReady || scrubTo != null
    }

    BackHandler {
        if (optionsOpen) { optionsOpen = false; focus.requestFocus() }
        else if (chromeVisible && player.isPlaying) chromeVisible = false
        else playback.close()
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).focusRequester(focus).focusable()
            .onPreviewKeyEvent { event ->
                val ok = event.nativeKeyEvent.keyCode.let { it == KeyEvent.KEYCODE_DPAD_CENTER || it == KeyEvent.KEYCODE_ENTER }
                if (ok && event.type == KeyEventType.KeyUp) {
                    // The release that ends a long press (the panel is open by then) does nothing else.
                    if (okLongPressed) { okLongPressed = false; return@onPreviewKeyEvent true }
                    if (!optionsOpen) { okPressed(); return@onPreviewKeyEvent true }
                }
                // Back with the panel open: both halves of the press are taken here and the panel closes on the release.
                // Closing it on the press let the release reach the BackHandler, which then closed the player too (one
                // press, two steps back).
                if (event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK && (optionsOpen || backClosedPanel)) {
                    if (event.type == KeyEventType.KeyDown) backClosedPanel = true
                    else if (event.type == KeyEventType.KeyUp && backClosedPanel) {
                        backClosedPanel = false
                        optionsOpen = false
                        focus.requestFocus()
                    }
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                lastInput++
                // The panel's rows take the D-pad while it's open (Back is handled above). Up from its first row (the way
                // back from the ▼ that opened it) and Left (nothing is left of it) close it and bring the controls back;
                // both did nothing.
                if (optionsOpen) {
                    val code = event.nativeKeyEvent.keyCode
                    val closes = code == KeyEvent.KEYCODE_DPAD_LEFT ||
                        (code == KeyEvent.KEYCODE_DPAD_UP && !focusManager.moveFocus(FocusDirection.Up))
                    if (!closes) return@onPreviewKeyEvent code == KeyEvent.KEYCODE_DPAD_UP
                    optionsOpen = false; chromeVisible = true; focus.requestFocus()
                    return@onPreviewKeyEvent true
                }
                val live = playback.item is PlaybackItem.Live
                val code = event.nativeKeyEvent.keyCode
                val openOptions = code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_INFO || code == KeyEvent.KEYCODE_CAPTIONS ||
                    ((code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) && event.nativeKeyEvent.repeatCount == 1) ||
                    (code == KeyEvent.KEYCODE_DPAD_DOWN && !live && chromeVisible)
                if (openOptions) {
                    if (ok) okLongPressed = true
                    optionsOpen = true; chromeVisible = false; return@onPreviewKeyEvent true
                }
                // OK itself acts on release (see above).
                if (ok) return@onPreviewKeyEvent true
                when (code) {
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> { if (live) zap(-1) else playback.nextEpisode(1); true }
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> { if (live) zap(1) else playback.nextEpisode(-1); true }
                    KeyEvent.KEYCODE_DPAD_UP -> { if (live) { zap(-1); true } else { chromeVisible = true; true } }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { if (live) { zap(1); true } else { chromeVisible = true; true } }
                    KeyEvent.KEYCODE_DPAD_LEFT -> { if (!live) scrub(-1, event.nativeKeyEvent.repeatCount); true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { if (!live) scrub(1, event.nativeKeyEvent.repeatCount); true }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { if (!live) scrub(1, event.nativeKeyEvent.repeatCount, base = 30); true }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> { if (!live) scrub(-1, event.nativeKeyEvent.repeatCount, base = 30); true }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { togglePlay(); chromeVisible = true; true }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> { playback.play(); true }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> { playback.pause(); chromeVisible = true; true }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> { if (live) zap(1) else playback.nextEpisode(1); true }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { if (live) zap(-1) else playback.nextEpisode(-1); true }
                    else -> false
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    this.player = player
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            update = { it.resizeMode = aspect.resizeMode },
            modifier = aspect.frameRatio?.let { Modifier.align(Alignment.Center).fillMaxHeight().aspectRatio(it, matchHeightConstraintsFirst = true) }
                ?: Modifier.fillMaxSize(),
        )

        if (message == null && status == null) {
            PlayerCenterIndicator(buffering = playback.buffering && scrubTo == null, paused = !playback.playWhenReady && !playback.buffering && flash == null && item !is PlaybackItem.Live)
        }
        flash?.let { PlayPauseFlash(it) }
        if ((chromeVisible || message != null) && !optionsOpen) PlayerChrome(item, playback.position, playback.duration, playback.buffered, scrubTo, playback.liveNow, playback.liveNext)

        val c = MarqueeTheme.colors
        message?.let {
            Column(Modifier.align(Alignment.Center).marqueeGlass(MarqueeShapes.lg, tint = c.surface100.copy(alpha = 0.84f), darkGlass = true).padding(MarqueeDimens.space6),
                verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space2)) {
                MarqueeNotice(it)
                Text("Press Back to close" + if (item is PlaybackItem.Live) ", or change channel" else "",
                    style = MarqueeTheme.type.body, color = c.inkMuted)
            }
        }

        upNext?.let { seconds ->
            // The Apple TV app's Up Next card: the next episode's picture and title, and a countdown.
            val ep = item as? PlaybackItem.EpisodeItem
            val nextEp = ep?.let { EpisodeNavigation.neighbor(it.episode.id, it.episodes, 1) }
            Row(Modifier.align(Alignment.BottomEnd).padding(end = MarqueeDimens.safeX, bottom = if (chromeVisible) MarqueeSizes.abovePlayerControls else MarqueeDimens.safeY)
                .marqueeGlass(MarqueeShapes.lg, tint = c.surface100.copy(alpha = 0.84f), darkGlass = true).padding(MarqueeDimens.space4),
                horizontalArrangement = Arrangement.spacedBy(MarqueeDimens.space4),
                verticalAlignment = Alignment.CenterVertically) {
                val still = nextEp?.imageURL ?: ep?.series?.backdropURL
                if (still != null) {
                    AsyncImage(still, null, Modifier.size(MarqueeSizes.upNextArtWidth, MarqueeSizes.upNextArtHeight).clip(MarqueeShapes.md),
                        contentScale = ContentScale.Crop)
                }
                Column(Modifier.width(MarqueeSizes.upNextText), verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1)) {
                    Text("UP NEXT IN $seconds", style = MarqueeTheme.type.overline, color = c.accent)
                    Text(nextEp?.let { "S${it.season}, E${it.number} · ${it.title}" } ?: "Next episode", style = MarqueeTheme.type.headline,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Press OK to play now", style = MarqueeTheme.type.caption, color = c.inkMuted)
                }
            }
        }

        status?.let {
            Box(Modifier.align(Alignment.TopCenter).padding(top = MarqueeDimens.safeY)
                .marqueeGlass(MarqueeShapes.pill, tint = MarqueeDarkColors.material, darkGlass = true).padding(horizontal = MarqueeDimens.space6, vertical = MarqueeDimens.space3)) {
                Text(it, style = MarqueeTheme.type.callout)
            }
        }

        // Like the Apple player: the button stays for a few seconds after entering an intro/credits, then only with
        // the controls showing.
        skipPrompt?.takeIf { (it.isFresh || chromeVisible) && upNext == null && !optionsOpen }?.let { prompt ->
            Box(Modifier.align(Alignment.BottomEnd).padding(end = MarqueeDimens.safeX, bottom = if (chromeVisible) MarqueeSizes.abovePlayerControls else MarqueeDimens.safeY)
                .height(MarqueeSizes.button).background(c.focusOnArt, MarqueeShapes.pill).padding(horizontal = MarqueeSizes.buttonPadding),
                contentAlignment = Alignment.Center) {
                Text(if (prompt.segment.kind == SkipSegment.Kind.CREDITS) "Skip credits" else if (prompt.segment.kind == SkipSegment.Kind.RECAP) "Skip recap" else "Skip intro",
                    color = c.onFocusOnArt, style = MarqueeTheme.type.headline)
            }
        }

        if (optionsOpen) {
            PlayerOptionsPanel(
                tracks = playback.tracks, aspect = aspect, sleep = playback.sleep, sleepRemaining = playback.sleepRemaining,
                isLive = item is PlaybackItem.Live,
                onAudio = { player.selectTrack(it) },
                onSubtitle = { c -> if (c == null) player.subtitlesOff() else player.selectTrack(c) },
                onAspect = { aspect = it },
                onSleep = { playback.setSleepTimer(it) },
                actionsTitle = if (item is PlaybackItem.Live) "Channel" else "Episodes",
                actions = playerActions(item, favorite,
                    // Focus back to the player: closing the panel this way left it nowhere, so the remote's keys did
                    // nothing (or reached the page hidden under the player).
                    onEpisode = { offset -> optionsOpen = false; focus.requestFocus(); playback.nextEpisode(offset) },
                    onGoToShow = { id -> scope.launch { playback.saveProgress(); onGoToShow(id) } },
                    onFavorite = { live ->
                        val on = !favorite
                        favorite = on
                        scope.launch { app.library.setFavorite(live.channel.id, on) }
                    }),
            )
        }
    }
}

/** The options panel's shortcuts: next and previous episode (named, so the viewer sees where it goes), or the live
 * channel's favourite toggle. */
private fun playerActions(item: PlaybackItem, favorite: Boolean, onEpisode: (Int) -> Unit, onFavorite: (PlaybackItem.Live) -> Unit,
                          onGoToShow: (String) -> Unit): List<PlayerAction> =
    when (item) {
        is PlaybackItem.EpisodeItem -> listOfNotNull(
            EpisodeNavigation.neighbor(item.episode.id, item.episodes, 1)?.let { PlayerAction("Next episode · S${it.season}, E${it.number}") { onEpisode(1) } },
            EpisodeNavigation.neighbor(item.episode.id, item.episodes, -1)?.let { PlayerAction("Previous episode · S${it.season}, E${it.number}") { onEpisode(-1) } },
            // Stops playback and opens the show's page (an episode started from Home has no page under the player).
            PlayerAction("Go to show") { onGoToShow(item.series.id) },
        )
        is PlaybackItem.Live -> listOf(PlayerAction(if (favorite) "Remove from favorites" else "Add to favorites") { onFavorite(item) })
        else -> emptyList()
    }
