package de.robinrehbein.birdy.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.ReviveUi
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.ButtonStyle
import de.robinrehbein.birdy.ui.GameButton
import de.robinrehbein.birdy.ui.Heading
import de.robinrehbein.birdy.ui.Panel
import de.robinrehbein.birdy.ui.ProgressBar
import de.robinrehbein.birdy.ui.Scrim

/**
 * "Weiterfliegen?" revive offer:
 * - NO background tap-to-decline (taps outside buttons are swallowed safely).
 * - 5.5s countdown bar with primary accept CTA (Free Daily / Watch Ad / 50 Coins).
 * - Explicit Decline button disabled while [ReviveUi.declineLocked] (0.6s lock).
 */
@Composable
fun ReviveScreen(ui: ReviveUi, onCommand: (UiCommand) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxSize()
            .clickable(source, indication = null) {}, // swallow taps; never auto-decline
        contentAlignment = Alignment.Center,
    ) {
        Scrim(Modifier.fillMaxSize())

        Panel(Modifier.padding(16.dp)) {
            Heading(ui.title, Modifier.padding(bottom = 12.dp), size = 38.sp)
            val barColor = if (ui.percent < 30) BirdyColors.Danger else BirdyColors.Orange
            ProgressBar(ui.percent, Modifier.fillMaxWidth().padding(bottom = 16.dp), height = 10.dp, fill = barColor)
            val acceptStyle = when {
                ui.freeDaily -> ButtonStyle.Secondary
                ui.coins -> ButtonStyle.Gold
                else -> ButtonStyle.Primary
            }
            GameButton(
                ui.accept.label,
                { onCommand(UiCommand.ReviveAccept) },
                Modifier.fillMaxWidth(),
                acceptStyle,
                enabled = ui.accept.enabled,
            )
            GameButton(
                ui.decline,
                { onCommand(UiCommand.ReviveDecline) },
                Modifier.fillMaxWidth().padding(top = 12.dp),
                ButtonStyle.Muted,
                enabled = !ui.declineLocked,
            )
        }
    }
}
