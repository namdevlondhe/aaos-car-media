package dev.namdev.carmedia.playback

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.SessionCommand

/**
 * Shuffle and repeat as custom buttons. The AAOS media center and Android Auto show custom buttons next to the
 * transport controls; the icon follows the current mode, so the buttons are rebuilt whenever it changes.
 */
@OptIn(UnstableApi::class)
object PlaybackButtons {
    val SHUFFLE = SessionCommand("dev.namdev.carmedia.SHUFFLE", Bundle.EMPTY)
    val REPEAT = SessionCommand("dev.namdev.carmedia.REPEAT", Bundle.EMPTY)

    fun forPlayer(player: Player): List<CommandButton> = listOf(
        CommandButton.Builder(
            if (player.shuffleModeEnabled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF,
        )
            .setDisplayName(if (player.shuffleModeEnabled) "Shuffle on" else "Shuffle off")
            .setSessionCommand(SHUFFLE)
            .build(),
        CommandButton.Builder(
            when (player.repeatMode) {
                Player.REPEAT_MODE_ALL -> CommandButton.ICON_REPEAT_ALL
                Player.REPEAT_MODE_ONE -> CommandButton.ICON_REPEAT_ONE
                else -> CommandButton.ICON_REPEAT_OFF
            },
        )
            .setDisplayName(
                when (player.repeatMode) {
                    Player.REPEAT_MODE_ALL -> "Repeat all"
                    Player.REPEAT_MODE_ONE -> "Repeat one"
                    else -> "Repeat off"
                },
            )
            .setSessionCommand(REPEAT)
            .build(),
    )

    /** Applies a button press. Returns false for commands this app does not know. */
    fun handle(command: SessionCommand, player: Player): Boolean {
        when (command.customAction) {
            SHUFFLE.customAction -> player.shuffleModeEnabled = !player.shuffleModeEnabled
            REPEAT.customAction -> player.repeatMode = nextRepeatMode(player.repeatMode)
            else -> return false
        }
        return true
    }

    /** Off → all → one → off, the order most car media apps use. */
    fun nextRepeatMode(mode: Int): Int = when (mode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
    }
}
