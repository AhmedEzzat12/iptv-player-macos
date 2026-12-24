package app.tuner.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.tv.material3.Text
import app.tuner.core.audio.SleepTimer
import app.tuner.core.audio.SleepTimerOption
import app.tuner.player.TrackChoice
import app.tuner.player.VideoAspect
import app.tuner.player.trackChoices
import app.tuner.tv.designsystem.MarqueeDimens
import app.tuner.tv.designsystem.MarqueeListRow
import app.tuner.tv.designsystem.MarqueeShapes
import app.tuner.tv.designsystem.MarqueeSizes
import app.tuner.tv.designsystem.MarqueeTheme
import app.tuner.tv.designsystem.marqueeGlass
import app.tuner.tv.ui.initialFocus

private data class Row(val key: String, val title: String, val selected: Boolean, val onClick: () -> Unit)

/** A shortcut at the top of the options panel (next episode, favourite channel…). */
data class PlayerAction(val title: String, val onClick: () -> Unit)

/**
 * The player's options, a panel on the right like the Apple TV app's: shortcuts first (`actions`: next and previous
 * episode, or add the channel to Favorites), then Audio, Subtitles, Picture and Sleep Timer.
 * Opened with ▼ while the controls are showing (movies and episodes), or with the remote's menu/info/captions
 * key or a long press on OK (live TV, where ▼ changes channel).
 */
@Composable
fun PlayerOptionsPanel(
    tracks: Tracks,
    aspect: VideoAspect,
    sleep: SleepTimer?,
    sleepRemaining: Double?,
    isLive: Boolean,
    onAudio: (TrackChoice) -> Unit,
    onSubtitle: (TrackChoice?) -> Unit,
    onAspect: (VideoAspect) -> Unit,
    onSleep: (SleepTimerOption?) -> Unit,
    actionsTitle: String = "",
    actions: List<PlayerAction> = emptyList(),
) {
    val audio = trackChoices(tracks, C.TRACK_TYPE_AUDIO)
    val subtitles = trackChoices(tracks, C.TRACK_TYPE_TEXT)
    val sections = buildList<Pair<String, List<Row>>> {
        if (actions.isNotEmpty()) add(actionsTitle to actions.mapIndexed { i, a -> Row("x$i${a.title}", a.title, false, a.onClick) })
        if (audio.size > 1) add("Audio" to audio.map { c -> Row("a${c.label}${c.index}", c.label, c.selected) { onAudio(c) } })
        // Ticks come from what the player has selected (a default or forced track can be on without being picked here).
        add("Subtitles" to (listOf(Row("s-off", "Off", subtitles.none { it.selected }) { onSubtitle(null) }) +
            subtitles.map { c -> Row("s${c.label}${c.index}", c.label, c.selected) { onSubtitle(c) } }))
        add("Picture" to VideoAspect.entries.map { a -> Row("p${a.name}", a.title, a == aspect) { onAspect(a) } })
        val timer = sleep?.option
        add("Sleep timer" to buildList {
            add(Row("t-off", "Off", timer == null) { onSleep(null) })
            SleepTimerOption.presets.forEach { o ->
                val minutes = (o as SleepTimerOption.Minutes).minutes
                add(Row("t$minutes", "$minutes minutes", timer == o) { onSleep(o) })
            }
            add(Row("t-end", if (isLive) "When this programme ends" else "When this ends", timer == SleepTimerOption.EndOfItem) { onSleep(SleepTimerOption.EndOfItem) })
        })
    }
    // The first shortcut when there are any (Next episode is what's usually wanted), else the first section's choice.
    val firstSelected = if (actions.isNotEmpty()) sections.first().second.first().key
        else sections.firstOrNull()?.second?.firstOrNull { it.selected }?.key
    val c = MarqueeTheme.colors

    // A Liquid Glass panel on the right with `radius-xl`, overline headings and MarqueeListRow choices.
    // The ticked choice keeps a check, not a fill, so the focused row is the only bright one.
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.4f to Color.Transparent, 1f to c.scrim.copy(alpha = 0.6f)))) {
        LazyColumn(
            Modifier.align(Alignment.CenterEnd).padding(vertical = MarqueeDimens.safeY, horizontal = MarqueeDimens.safeX).width(MarqueeSizes.playerPanel).fillMaxHeight()
                .marqueeGlass(MarqueeShapes.xl, tint = c.surface100.copy(alpha = 0.84f), darkGlass = true).padding(horizontal = MarqueeDimens.space3),
            verticalArrangement = Arrangement.spacedBy(MarqueeDimens.space1),
            contentPadding = PaddingValues(vertical = MarqueeDimens.space4),
        ) {
            for ((title, rows) in sections) {
                item(key = "h$title") {
                    Text(
                        (if (title == "Sleep timer" && sleepRemaining != null) "$title · ${SleepTimer.label(sleepRemaining)} left" else title).uppercase(),
                        style = MarqueeTheme.type.overline, color = c.inkMuted,
                        modifier = Modifier.padding(start = MarqueeDimens.space4, top = MarqueeDimens.space4, bottom = MarqueeDimens.space2),
                    )
                }
                items(rows, key = { it.key }) { row ->
                    val isAction = row.key.startsWith("x")
                    MarqueeListRow(
                        label = row.title,
                        onClick = row.onClick,
                        modifier = Modifier.initialFocus(enabled = row.key == firstSelected),
                        ticked = if (isAction) null else row.selected,
                        chevron = isAction,
                    )
                }
            }
        }
    }
}
