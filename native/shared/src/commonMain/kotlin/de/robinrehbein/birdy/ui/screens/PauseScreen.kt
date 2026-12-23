package de.robinrehbein.birdy.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import de.robinrehbein.birdy.ui.MinTouchTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.ButtonStyle
import de.robinrehbein.birdy.ui.GameButton
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.Heading
import de.robinrehbein.birdy.ui.Panel
import de.robinrehbein.birdy.ui.Scrim
import de.robinrehbein.birdy.ui.StatsGrid
import de.robinrehbein.birdy.ui.displayFont

/**
 * Pause screen: shows run stats, sound toggle, Continue, and Menu.
 */
@Composable
fun PauseScreen(state: UiState, strings: Strings, onCommand: (UiCommand) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.fillMaxSize().clickable(source, indication = null, onClickLabel = strings.t("continue")) { onCommand(UiCommand.Resume) },
        contentAlignment = Alignment.Center,
    ) {
        Scrim(Modifier.fillMaxSize())
        Panel(
            Modifier
                .padding(16.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Heading(strings.t("pause"), Modifier.padding(bottom = 14.dp))
            StatsGrid(
                listOf(
                    strings.t("score") to state.score.toString(),
                    strings.t("coins") to state.runCoins.toString(),
                    strings.t("zoneLabel") to (state.zone + 1).toString(),
                ),
                Modifier.padding(bottom = 12.dp),
            )
            // Quick Sound toggle inside Pause
            val soundState = strings.t(if (state.muted) "stateOff" else "stateOn")
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .heightIn(min = MinTouchTarget)
                    .background(if (state.muted) BirdyColors.PanelInset else BirdyColors.MissionDone, RoundedCornerShape(12.dp))
                    .border(2.5.dp, BirdyColors.Ink, RoundedCornerShape(12.dp))
                    .toggleable(value = !state.muted, role = Role.Switch) { onCommand(UiCommand.SetMuted(!it)) }
                    .semantics { stateDescription = soundState }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                GameIcon(if (state.muted) "mute" else "sound", size = 22.dp, modifier = Modifier.padding(end = 8.dp))
                BasicText(
                    strings.t(if (state.muted) "muteOff" else "muteOn"),
                    style = TextStyle(fontFamily = displayFont(), fontSize = 15.sp, color = BirdyColors.Ink),
                )
            }
            GameButton(strings.t("continue"), { onCommand(UiCommand.Resume) }, Modifier.fillMaxWidth())
            GameButton(
                strings.t("menu"),
                { onCommand(UiCommand.GoToMenu) },
                Modifier.fillMaxWidth().padding(top = 10.dp),
                ButtonStyle.Secondary,
            )
        }
    }
}
