package app.tuner.player

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.session.MediaSession
import app.tuner.core.audio.SleepTimer
import app.tuner.core.audio.SleepTimerOption
import app.tuner.core.models.Channel
import app.tuner.core.models.EndOfMediaStall
import app.tuner.core.models.EpisodeNavigation
import app.tuner.core.models.MediaKind
import app.tuner.core.models.Program
import app.tuner.core.models.UpNextCountdown
import app.tuner.core.models.WatchProgress
import app.tuner.core.net.HttpClient
import app.tuner.core.providers.XtreamURLs
import app.tuner.core.services.LiveWatchdog
import app.tuner.core.skip.SkipSegment
import app.tuner.core.skip.SkipSegmentService
import app.tuner.core.skip.SkipSegments
import app.tuner.core.skip.SkipTracker
import app.tuner.data.PlayableStream
import app.tuner.shared.AntennaApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * One playback from open to close, for both apps' players: ExoPlayer with per-stream headers; Xtream live asked as TS,
 * retried as M3U8 once; the live watchdog with failover and reconnects; resume and progress saving as
 * PlayerSlot.saveProgress; channel up/down; Up Next for episodes; skip segments; the sleep timer; a stall within 15 s of
 * the end counts as the end. Its properties are Compose state. Controls, gestures and keys belong to each app's screen.
 *
 * The screen starts it with `run()`, which lasts as long as the player is open, and ends it with `release()`. `scope` has
 * to be on the main thread. Playback that finishes by itself (the end, the sleep timer) calls `onClose`; `onPaused` tells
 * the screen to bring its controls up, also when the pause came from outside (a headset, the system's media controls).
 */
@Stable
@OptIn(UnstableApi::class)
class PlaybackController(
    context: Context,
    private val app: AntennaApplication,
    private val scope: CoroutineScope,
    initial: PlaybackItem,
    /** Phones share the speaker: pause for calls and other players, and when headphones are unplugged. */
    handheld: Boolean = false,
    private val onPaused: () -> Unit = {},
    private val onClose: () -> Unit,
) {
    var item by mutableStateOf(initial)
        private set
    /** Why playback failed; null while it's fine. */
    var message by mutableStateOf<String?>(null)
        private set
    /** A passing notice: "Reconnecting (2/10)…", "Skipped intro". */
    var status by mutableStateOf<String?>(null)
        private set
    /** The player's play/pause intent as Compose state. Read straight from ExoPlayer, the pause symbol only appeared
     * when something else redrew the screen, and a pause from outside (Assistant, the system's media controls) never
     * showed the controls. */
    var playWhenReady by mutableStateOf(true)
        private set
    var position by mutableDoubleStateOf(0.0)
        private set
    var duration by mutableDoubleStateOf(0.0)
        private set
    var buffered by mutableDoubleStateOf(0.0)
        private set
    var buffering by mutableStateOf(true)
        private set
    /** Seconds until the next episode starts, while its countdown shows. */
    var upNext by mutableStateOf<Int?>(null)
        private set
    var liveNow by mutableStateOf<Program?>(null)
        private set
    var liveNext by mutableStateOf<Program?>(null)
        private set
    var tracks by mutableStateOf(Tracks.EMPTY)
        private set
    var sleep by mutableStateOf<SleepTimer?>(null)
        private set
    var sleepRemaining by mutableStateOf<Double?>(null)
        private set
    var skipPrompt by mutableStateOf<SkipTracker.Prompt?>(null)
        private set

    private var triedM3U8 = false
    private val skipTracker = SkipTracker()
    private var skipRaw: List<SkipSegment>? = null
    private var skipApplied = false
    // Live watchdog: a stalled stream fails over to the same channel in another playlist, else reconnects.
    private val watchdog = LiveWatchdog()
    private var originalChannel: Channel? = null
    private val failoverTried = HashSet<String>()
    private var recovering = false
    /** Counts loads, so one overtaken by a newer pick (quick channel changes) gives way when its address arrives. */
    private var loads = 0
    private var inBackground = false
    private var resumeOnReturn = false

    val player: ExoPlayer = ExoPlayer.Builder(context, DefaultRenderersFactory(context).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
        .build().apply {
            playWhenReady = true
            if (handheld) {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
                setHandleAudioBecomingNoisy(true)
            }
        }

    // Assistant ("pause", "resume"), remote media keys and the system's now-playing controls act on this player. Its id
    // is unique per player: a new player can be composed before the last one's session is released (one fixed id
    // crashed the app with "Session ID must be unique").
    private val session = MediaSession.Builder(context, player).setId("antenna-player-" + java.util.UUID.randomUUID()).apply {
        (context as? Activity)?.let { activity ->
            setSessionActivity(PendingIntent.getActivity(activity, 0,
                Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE))
        }
    }.build()

    /** Now/next for the live chrome; reloaded when the current programme ends while watching. */
    private suspend fun loadLiveGuide(channel: Channel) {
        val key = channel.epgKey ?: return
        val now = Instant.now()
        val progs = app.library.programs(listOf(key), now, now.plusSeconds(6 * 3600))[key].orEmpty()
        liveNow = progs.firstOrNull { it.isLive(now) }
        liveNext = progs.firstOrNull { !it.start.isBefore(liveNow?.end ?: now) && it != liveNow }
    }

    private fun mediaSource(stream: PlayableStream): MediaSource {
        val factory = OkHttpDataSource.Factory(HttpClient.shared).setUserAgent(stream.userAgent)
            .setDefaultRequestProperties(stream.referrer?.let { mapOf("Referer" to it) } ?: emptyMap())
        // Title and artwork for the system's now-playing UI (never the URL, which can hold the account).
        val meta = androidx.media3.common.MediaMetadata.Builder().setTitle(item.title).setArtist(item.subtitle).apply {
            when (val i = item) {
                is PlaybackItem.MovieItem -> i.movie.posterURL
                is PlaybackItem.EpisodeItem -> i.series.coverURL
                is PlaybackItem.Live -> i.channel.logoURL
                is PlaybackItem.Catchup -> i.channel.logoURL
            }?.let { setArtworkUri(android.net.Uri.parse(it)) }
        }.build()
        val mediaItem = MediaItem.Builder().setUri(stream.url).setMediaMetadata(meta).build()
        val path = stream.url.substringBefore('?').lowercase()
        return if (path.endsWith(".m3u8") || path.contains("/hls/")) {
            HlsMediaSource.Factory(factory).setAllowChunklessPreparation(true).createMediaSource(mediaItem)
        } else {
            // IPTV TS often starts mid-GOP. Not FLAG_DETECT_ACCESS_UNITS: on streams that mark their frames (the standard
            // requires it) it handed the decoder each frame in two pieces, and strict decoders froze on the first
            // picture while the sound, and so the watchdog, went on.
            val extractors = DefaultExtractorsFactory().setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
            ProgressiveMediaSource.Factory(factory, extractors).createMediaSource(mediaItem)
        }
    }

    suspend fun saveProgress(completed: Boolean = false) {
        val d = player.duration.takeIf { it != C.TIME_UNSET && it > 0 }?.div(1000.0) ?: return
        val p = if (completed) d else player.currentPosition / 1000.0
        if (p <= 5 && !completed) return
        val record = when (val it = item) {
            is PlaybackItem.MovieItem -> WatchProgress(it.movie.id, MediaKind.MOVIE, it.movie.sourceId, title = it.movie.name,
                subtitle = it.movie.year, posterURL = it.movie.backdropURL ?: it.movie.posterURL, position = p, duration = d)
            is PlaybackItem.EpisodeItem -> WatchProgress(it.episode.id, MediaKind.EPISODE, it.episode.sourceId, seriesId = it.series.id,
                title = it.series.name, subtitle = "S${it.episode.season}, E${it.episode.number} · ${it.episode.title}",
                posterURL = it.episode.imageURL ?: it.series.backdropURL ?: it.series.coverURL, position = p, duration = d)
            is PlaybackItem.Live, is PlaybackItem.Catchup -> return
        }
        app.library.saveProgress(record)
    }

    /** Intro/credits timings for a movie or episode (cached; looked up online by IMDb/TMDb id from its metadata). */
    private fun loadSkipSegments(target: PlaybackItem) {
        val lookup: suspend () -> SkipSegmentService.Lookup? = when (target) {
            is PlaybackItem.MovieItem -> suspend {
                val meta = runCatching { app.metadata.metadata(target.movie) }.getOrNull()
                SkipSegmentService.Lookup(target.movie.id, meta?.imdbId, meta?.tmdbId ?: target.movie.tmdbId)
            }
            is PlaybackItem.EpisodeItem -> suspend {
                val meta = runCatching { app.metadata.metadata(target.series) }.getOrNull()
                SkipSegmentService.Lookup(target.episode.id, meta?.imdbId, meta?.tmdbId,
                    season = target.episode.season, episode = target.episode.number)
            }
            else -> return
        }
        scope.launch {
            val found = runCatching { lookup()?.let { app.skips.segments(it, allowNetwork = true) } }.getOrNull().orEmpty()
            if (item == target) skipRaw = found
        }
    }

    private suspend fun load(target: PlaybackItem, requestedFormat: XtreamURLs.LiveFormat? = null, automatic: Boolean = false) {
        // Settings → Playback → Live stream format: TS first (HLS if it fails), or HLS only.
        if (requestedFormat == null && app.prefs.liveFormat == "hls") triedM3U8 = true
        val format = requestedFormat ?: if (triedM3U8) XtreamURLs.LiveFormat.M3U8 else XtreamURLs.LiveFormat.TS
        if (target is PlaybackItem.Live) {
            if (!automatic) { originalChannel = target.channel; failoverTried.clear(); failoverTried += target.channel.id; status = null }
            watchdog.started(System.currentTimeMillis() / 1000.0, isRetry = automatic)
        } else status = null
        message = null
        buffering = true
        upNext = null
        liveNow = null
        liveNext = null
        skipRaw = null
        skipApplied = false
        skipPrompt = null
        skipTracker.setSegments(emptyList())
        val generation = ++loads
        player.stop() // close the old stream first: single-connection accounts refuse a second one
        try {
            val stream = when (target) {
                is PlaybackItem.Live -> {
                    loadLiveGuide(target.channel)
                    app.resolver.live(target.channel, format).also { app.library.recordWatched(target.channel.id) }
                }
                is PlaybackItem.Catchup -> app.resolver.catchup(target.channel, target.program).also { app.library.recordWatched(target.channel.id) }
                is PlaybackItem.MovieItem -> app.resolver.movie(target.movie)
                is PlaybackItem.EpisodeItem -> app.resolver.episode(target.episode)
            }
            val startAt = if (!app.prefs.resumePlayback) null else when (target) {
                is PlaybackItem.MovieItem -> target.startAt
                is PlaybackItem.EpisodeItem -> target.startAt
                is PlaybackItem.Live, is PlaybackItem.Catchup -> null
            }
            // Another channel or title was picked while this one's address was being looked up: that one plays.
            if (generation != loads) return
            loadSkipSegments(target)
            player.setMediaSource(mediaSource(stream))
            player.prepare()
            if (startAt != null && startAt > 10) player.seekTo((startAt * 1000).toLong())
            player.playWhenReady = !inBackground
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (generation != loads) return
            message = HttpClient.describe(e, "This stream couldn't be opened")
            buffering = false
        }
    }

    /** Live stream died: try the same channel in another playlist, else reconnect with backoff (PlayerSlot.streamDied). */
    private fun streamDied(reason: String) {
        val live = item as? PlaybackItem.Live ?: return
        if (recovering) return
        recovering = true
        player.stop()
        scope.launch {
            try {
                val base = originalChannel ?: live.channel
                val alternates = if (!app.prefs.autoFailover) emptyList() else runCatching { app.library.alternateChannels(base) }.getOrDefault(emptyList())
                val next = (listOf(base) + alternates).firstOrNull { it.id !in failoverTried }
                if (next != null) {
                    failoverTried += next.id
                    status = "Switching to ${next.displayName}…"
                    item = live.copy(channel = next)
                    load(item, automatic = true)
                    return@launch
                }
                val attempt = watchdog.nextRetry()
                if (attempt > LiveWatchdog.MAX_RETRIES) {
                    status = null
                    message = "This channel isn't responding. ${reason.trimEnd('.')}."
                    return@launch
                }
                status = "Reconnecting ($attempt/${LiveWatchdog.MAX_RETRIES})…"
                buffering = true
                delay(watchdog.backoffSeconds(attempt) * 1000L)
                if (item !is PlaybackItem.Live) return@launch
                // Copies in other playlists get another chance after the reconnect; the channel itself isn't a "switch".
                failoverTried.clear()
                failoverTried += base.id
                item = live.copy(channel = base)
                load(item, automatic = true)
            } finally {
                recovering = false
            }
        }
    }

    fun switchTo(target: PlaybackItem, completedCurrent: Boolean = false) {
        scope.launch {
            saveProgress(completed = completedCurrent)
            item = target
            triedM3U8 = false
            load(target)
        }
    }

    fun zap(offset: Int) {
        val live = item as? PlaybackItem.Live ?: return
        val list = live.list.ifEmpty { listOf(live.channel) }
        val i = list.indexOfFirst { it.id == live.channel.id }.coerceAtLeast(0)
        switchTo(live.copy(channel = list[(i + offset).mod(list.size)]))
    }

    fun nextEpisode(offset: Int, completedCurrent: Boolean = false): Boolean {
        val ep = item as? PlaybackItem.EpisodeItem ?: return false
        val next = EpisodeNavigation.neighbor(ep.episode.id, ep.episodes, offset) ?: return false
        switchTo(ep.copy(episode = next, startAt = null), completedCurrent = completedCurrent)
        return true
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            buffering = state == Player.STATE_BUFFERING
            // A live stream never ends: the connection dropped, so recover instead of closing.
            if (state == Player.STATE_ENDED && item is PlaybackItem.Live) { streamDied("The stream ended"); return }
            if (state == Player.STATE_ENDED) scope.launch {
                saveProgress(completed = true)
                if (sleep?.isEndOfItem == true || !app.prefs.autoplayNextEpisode || !nextEpisode(1)) onClose()
            }
        }

        override fun onTracksChanged(newTracks: Tracks) { tracks = newTracks }

        override fun onPlayWhenReadyChanged(ready: Boolean, reason: Int) {
            playWhenReady = ready
            if (!ready) onPaused()
        }

        override fun onPlayerError(error: PlaybackException) {
            val live = item as? PlaybackItem.Live
            // Xtream live is asked as TS first; retry once as HLS before giving up (docs/android-parity.md).
            if (live != null && !triedM3U8 && live.channel.providerStreamId != null) {
                triedM3U8 = true
                // An internal retry: keep the failover state (original channel, tried copies, attempt count).
                scope.launch { load(live, XtreamURLs.LiveFormat.M3U8, automatic = true) }
                return
            }
            val code = (error.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode
            // A dropped connection on live TV is worth reconnecting; a refusal from the provider isn't.
            if (live != null && code == null) { streamDied("Playback failed: ${error.errorCodeName}"); return }
            message = when (code) {
                401, 403 -> "The provider refused this stream ($code). Check the account or its connection limit."
                404 -> "The provider doesn't have this stream (404)."
                503 -> "The provider has no playable copy of this title right now (503)."
                null -> "Playback failed: ${error.errorCodeName}"
                else -> "The provider answered with an error ($code)."
            }
        }
    }

    /** 0.5 s poll: time, progress saving (≤ every 9 s), Up Next, end-of-media stall. */
    private suspend fun follow() {
        var ticks = 0
        var lastPos = -1.0
        var lastBuffered = 0L
        var stalledSince = System.currentTimeMillis()
        while (true) {
            delay(500)
            ticks++
            position = player.currentPosition / 1000.0
            duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 }?.div(1000.0) ?: 0.0
            buffered = player.bufferedPosition / 1000.0
            if (ticks % 18 == 0) saveProgress()
            sleep?.let { timer ->
                val itemLeft = if (item is PlaybackItem.Live) liveNow?.end?.let { (it.toEpochMilli() - System.currentTimeMillis()) / 1000.0 }
                    else SleepTimer.itemTimeLeft(position, duration.takeIf { it > 0 }, player.playbackParameters.speed.toDouble())
                val left = timer.remaining(itemTimeLeft = itemLeft)
                sleepRemaining = left
                player.volume = SleepTimer.volumeFactor(left).toFloat()
                if (timer.shouldFire(left, isLive = item is PlaybackItem.Live)) {
                    sleep = null; sleepRemaining = null; player.volume = 1f
                    saveProgress(); onClose()
                }
            }
            skipRaw?.let { raw ->
                if (!skipApplied && duration > 0) { skipTracker.setSegments(SkipSegments.merge(raw, duration)); skipApplied = true }
                if (skipApplied) {
                    val (prompt, action) = skipTracker.update(position, duration, app.prefs.skipSegments, autoSkipCredits = false)
                    skipPrompt = prompt
                    if (action is SkipTracker.Action.AutoSkip) {
                        player.seekTo((action.segment.resolvedEnd(duration) * 1000).toLong())
                        status = when (action.segment.kind) { SkipSegment.Kind.CREDITS -> "Skipped credits"; SkipSegment.Kind.RECAP -> "Skipped recap"; else -> "Skipped intro" }
                    }
                } else skipPrompt = null
            }
            if (ticks % 2 == 0 && item is PlaybackItem.Live && message == null && !recovering) {
                val state = player.playbackState
                when (watchdog.tick(System.currentTimeMillis() / 1000.0, player.currentPosition / 1000.0, player.bufferedPosition / 1000.0,
                    ended = state == Player.STATE_ENDED, idle = state == Player.STATE_IDLE, paused = !player.playWhenReady)) {
                    LiveWatchdog.Result.DIED -> streamDied("Stream stopped responding")
                    LiveWatchdog.Result.RECOVERED -> status = null
                    LiveWatchdog.Result.OK -> if (status != null && state == Player.STATE_READY && player.isPlaying) status = null
                }
            }
            (item as? PlaybackItem.Live)?.let { live ->
                val endsAt = liveNow?.end ?: liveNext?.start
                if (endsAt != null && !endsAt.isAfter(Instant.now())) loadLiveGuide(live.channel)
            }
            if (item !is PlaybackItem.Live && duration > 0) {
                if (item is PlaybackItem.EpisodeItem) upNext = if (sleep?.isEndOfItem == true || !app.prefs.autoplayNextEpisode || app.prefs.upNextCountdown == 0) null
                    else UpNextCountdown.secondsLeft(position, duration, app.prefs.upNextCountdown)
                // Data still arriving (a slow rebuffer near the end) counts as progress: only a stream that has stopped
                // both playing and loading has run out (PlayerSlot.stalledAtEnd).
                val loaded = player.bufferedPosition
                val loading = loaded > lastBuffered + 250
                if (position != lastPos || !player.playWhenReady || loading) { lastPos = position; lastBuffered = loaded; stalledSince = System.currentTimeMillis() }
                if (player.playWhenReady && EndOfMediaStall.hasEnded(position, duration, (System.currentTimeMillis() - stalledSince) / 1000.0)) {
                    saveProgress(completed = true)
                    if (sleep?.isEndOfItem == true || !app.prefs.autoplayNextEpisode || !nextEpisode(1)) onClose()
                    stalledSince = System.currentTimeMillis()
                }
            }
        }
    }

    init { player.addListener(listener) }

    /** Opens the item and follows it until cancelled. */
    suspend fun run(): Unit = coroutineScope {
        launch { follow() }
        load(item)
    }

    fun release() {
        player.removeListener(listener)
        session.release()
        player.release()
    }

    /** Saves the resume point, then closes. */
    fun close() { scope.launch { saveProgress(); onClose() } }

    fun togglePlay() { player.playWhenReady = !player.playWhenReady }
    fun play() { player.playWhenReady = true }
    fun pause() { player.playWhenReady = false }

    fun seek(to: Double) {
        player.seekTo((to * 1000).toLong())
        skipTracker.userSeeked(to, duration.takeIf { it > 0 })
    }

    /** Jumps over the intro, recap or credits on offer. */
    fun skipSegment() {
        val prompt = skipPrompt ?: return
        player.seekTo((prompt.segment.resolvedEnd(duration.takeIf { it > 0 }) * 1000).toLong())
        skipPrompt = null
    }

    fun setSleepTimer(option: SleepTimerOption?) {
        sleep = option?.let { SleepTimer(it) }
        if (option == null) { sleepRemaining = null; player.volume = 1f }
    }

    fun dismissStatus() { status = null }

    /** Try Again after a failure: a movie or episode goes on from where it stopped. */
    fun retry() {
        val at = if (item is PlaybackItem.Live) null else player.currentPosition / 1000.0
        scope.launch {
            triedM3U8 = false
            load(item)
            if (at != null && at > 10) player.seekTo((at * 1000).toLong())
        }
    }

    /**
     * The app left the screen: phones have no background playback yet, so the picture and sound stop, and nothing (a
     * reconnect, a slow start) may start them again until it's back.
     */
    fun enterBackground() {
        inBackground = true
        resumeOnReturn = player.playWhenReady
        player.playWhenReady = false
        scope.launch { saveProgress() }
    }

    /** Back on screen: a live channel picks up at the present moment, not where it was paused. */
    fun enterForeground() {
        if (!inBackground) return
        inBackground = false
        if (!resumeOnReturn || message != null) return
        if (item is PlaybackItem.Live) scope.launch { load(item) } else player.playWhenReady = true
    }
}
