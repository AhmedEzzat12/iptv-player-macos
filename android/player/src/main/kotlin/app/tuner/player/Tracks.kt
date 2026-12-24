package app.tuner.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import java.util.Locale

/** Picture size choices, as in the Apple player's Aspect Ratio menu (`VideoAspect` in PlaybackEngine.swift). */
enum class VideoAspect(val title: String) {
    FIT("Fit"), FILL("Fill (crop)"), STRETCH("Stretch"), RATIO_16X9("16:9"), RATIO_4X3("4:3");

    /** How PlayerView scales the video inside its frame. */
    val resizeMode: Int @OptIn(UnstableApi::class) get() = when (this) {
        FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        STRETCH, RATIO_16X9, RATIO_4X3 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    }

    /** A forced frame shape (the video is stretched into it), or null to use the whole screen. */
    val frameRatio: Float? get() = when (this) {
        RATIO_16X9 -> 16f / 9f
        RATIO_4X3 -> 4f / 3f
        else -> null
    }
}

/** One selectable audio or subtitle track. */
data class TrackChoice(val group: Tracks.Group, val index: Int, val label: String, val selected: Boolean)

@OptIn(UnstableApi::class)
fun trackChoices(tracks: Tracks, type: Int): List<TrackChoice> {
    val out = ArrayList<TrackChoice>()
    for (group in tracks.groups) {
        if (group.type != type) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            out += TrackChoice(group, i, trackLabel(group.getTrackFormat(i), out.size + 1), group.isTrackSelected(i))
        }
    }
    return out
}

/** "English · 5.1", "Arabic (Forced)", or "Track 2" when the stream names nothing. */
private fun trackLabel(format: Format, number: Int): String {
    val language = format.language?.takeIf { it.isNotEmpty() && it != C.LANGUAGE_UNDETERMINED && it != "und" }
        ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).ifEmpty { it } }
    val name = format.label?.takeIf { it.isNotBlank() } ?: language ?: "Track $number"
    val extras = buildList {
        if (language != null && format.label != null && !format.label!!.contains(language, ignoreCase = true)) add(language)
        when (format.channelCount) { 1 -> add("Mono"); 2 -> {}; 6 -> add("5.1"); 8 -> add("7.1"); Format.NO_VALUE -> {} else -> add("${format.channelCount} ch") }
        if (format.selectionFlags and C.SELECTION_FLAG_FORCED != 0) add("Forced")
    }
    return (listOf(name) + extras).joinToString(" · ")
}

fun ExoPlayer.selectTrack(choice: TrackChoice) {
    trackSelectionParameters = trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(choice.group.type, false)
        .setOverrideForType(TrackSelectionOverride(choice.group.mediaTrackGroup, choice.index))
        .build()
}

fun ExoPlayer.subtitlesOff() {
    trackSelectionParameters = trackSelectionParameters.buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        .build()
}
