package dev.namdev.carmedia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.namdev.hmi.theme.HmiTheme

/** Transport controls, with shuffle and repeat sent as the session's custom commands. */
@Composable
fun NowPlayingBar(playing: NowPlaying, client: LibraryClient, modifier: Modifier = Modifier) {
    val colors = HmiTheme.colors
    val dimens = HmiTheme.dimens
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = dimens.spacingL, vertical = dimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimens.spacingM),
    ) {
        Artwork(playing.artworkUri, Modifier.size(72.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(dimens.spacingXs)) {
            Text(playing.title, style = HmiTheme.typography.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(playing.artist, style = HmiTheme.typography.caption, color = colors.onSurfaceMuted, maxLines = 1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimens.spacingS),
            ) {
                LinearProgressIndicator(
                    progress = { playing.progress },
                    color = colors.primary,
                    trackColor = colors.surfaceRaised,
                    drawStopIndicator = {},
                    modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                )
                Text(
                    "${time(playing.positionMs)} / ${time(playing.durationMs)}",
                    style = HmiTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceMuted,
                )
            }
        }
        BarIcon(
            MediaIcons.Shuffle,
            if (playing.shuffle) "Shuffle on" else "Shuffle off",
            client::toggleShuffle,
            active = playing.shuffle,
        )
        BarIcon(MediaIcons.SkipPrevious, "Previous", client::previous)
        BarIcon(
            if (playing.isPlaying) MediaIcons.Pause else Icons.Filled.PlayArrow,
            if (playing.isPlaying) "Pause" else "Play",
            client::playPause,
            filled = true,
        )
        BarIcon(MediaIcons.SkipNext, "Next", client::next)
        BarIcon(
            if (playing.repeat == RepeatMode.One) MediaIcons.RepeatOne else MediaIcons.Repeat,
            "Repeat ${playing.repeat.name.lowercase()}",
            client::cycleRepeat,
            active = playing.repeat != RepeatMode.Off,
        )
    }
}

private fun time(ms: Long): String {
    val seconds = ms / 1_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
