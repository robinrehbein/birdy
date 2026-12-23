package de.robinrehbein.birdy.ui.screens

import androidx.compose.ui.semantics.Role
import de.robinrehbein.birdy.ui.fadeBottom
import de.robinrehbein.birdy.ui.MinTouchTarget
import de.robinrehbein.birdy.ui.ModalPadding
import de.robinrehbein.birdy.ui.InkText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.GameOverUi
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.platform.RewardKind
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.ButtonStyle
import de.robinrehbein.birdy.ui.GameButton
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.Heading
import de.robinrehbein.birdy.ui.OutlinedText
import de.robinrehbein.birdy.ui.Panel
import de.robinrehbein.birdy.ui.ProgressBar
import de.robinrehbein.birdy.ui.RichText
import de.robinrehbein.birdy.ui.Scrim
import de.robinrehbein.birdy.ui.bodyFont
import de.robinrehbein.birdy.ui.displayFont

/**
 * Game-over screen: score, best/coins, progress goal, Double-Coins & Start-Boost CTAs,
 * prominent Again CTA, Share Score button, and Menu link. Scrolls cleanly on short screens.
 */
@Composable
fun GameOverScreen(
    ui: GameOverUi,
    walletCoins: Int,
    walletBump: Int,
    strings: Strings,
    shortScreenHideWallet: Boolean,
    onCommand: (UiCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier.fillMaxSize().clickable(source, indication = null) { onCommand(UiCommand.GameOverTap) },
        contentAlignment = Alignment.Center,
    ) {
        Scrim(Modifier.fillMaxSize())
        val maxPanelH = maxHeight * 0.9f
        val short = shortScreenHideWallet

        Panel(
            Modifier
                .padding(ModalPadding)
                .heightIn(max = maxPanelH),
            padV = if (short) 12.dp else 18.dp,
        ) {
            // Score and progress scroll when they do not fit; the buttons below stay visible.
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f, fill = false).fillMaxWidth().fadeBottom(scroll.canScrollForward).verticalScroll(scroll),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Heading(strings.t("gameOver"), Modifier.padding(bottom = 0.dp), size = if (short) 26.sp else 32.sp)
                OutlinedText(ui.score.toString(), size = if (short) 52.sp else 76.sp, color = BirdyColors.White, thickness = 4.dp, down = 5.dp)
                BasicText(
                    "${strings.t("best")} ${ui.best}  ·  ${strings.t("coins")} ${ui.coins}",
                    Modifier.padding(bottom = 8.dp),
                    style = TextStyle(fontFamily = displayFont(), fontSize = 15.sp, color = BirdyColors.Ink.copy(alpha = 0.78f), textAlign = TextAlign.Center),
                )
                if (ui.deathCause != null) {
                    BasicText(ui.deathCause, Modifier.padding(bottom = 8.dp), style = TextStyle(fontFamily = bodyFont(), fontSize = 15.sp, color = BirdyColors.Ink, textAlign = TextAlign.Center))
                }
                if (ui.newBest) {
                    BasicText(strings.t("newBest"), Modifier.padding(bottom = 8.dp), style = TextStyle(fontFamily = displayFont(), fontSize = 21.sp, color = BirdyColors.Orange))
                } else if (ui.toBest != null) {
                    BasicText(ui.toBest, Modifier.padding(bottom = 8.dp), style = TextStyle(fontFamily = displayFont(), fontSize = 17.sp, color = BirdyColors.Ink, textAlign = TextAlign.Center))
                }
                if (ui.zoneReached != null) {
                    RichText(ui.zoneReached, Modifier.padding(bottom = 6.dp), size = 14.sp, color = BirdyColors.Orange, font = displayFont(), center = true)
                }
                if (ui.nextUnlock != null) {
                    NextUnlockBar(ui.nextUnlock.text, ui.nextUnlock.percent, ui.nextUnlock.ready) { onCommand(UiCommand.NextUnlock) }
                } else if (ui.goalMission != null) {
                    MissionRow(ui.goalMission, Modifier.padding(bottom = 6.dp))
                }
                for ((line, reward) in ui.achievementLines) AchievementLine(line, reward)
                if (ui.missionsSummary != null) {
                    BasicText(ui.missionsSummary, Modifier.padding(top = 2.dp, bottom = 8.dp), style = TextStyle(fontFamily = bodyFont(), fontSize = 13.sp, color = BirdyColors.Ink.copy(alpha = 0.75f), textAlign = TextAlign.Center))
                }
            }

            // Rewarded CTAs (Double Coins & Start-Boost)
            if (ui.doubleCoins != null) {
                GameButton(
                    ui.doubleCoins.label,
                    { onCommand(UiCommand.RequestRewardedAd(RewardKind.DoubleCoins)) },
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    ButtonStyle.Gift,
                    enabled = ui.doubleCoins.enabled,
                )
            }
            if (ui.startBoostAd != null) {
                GameButton(
                    if (ui.startBoostArmed) "✓ [magnet]" else ui.startBoostAd.label,
                    { onCommand(UiCommand.RequestRewardedAd(RewardKind.StartBoost)) },
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    if (ui.startBoostArmed) ButtonStyle.Secondary else ButtonStyle.Purple,
                    enabled = ui.startBoostAd.enabled && !ui.startBoostArmed,
                    description = if (ui.startBoostArmed) "✓ " + cleanLabel(ui.startBoostAd.label) else null,
                )
            }

            // Primary Retry CTA
            GameButton(
                strings.t("again"),
                { onCommand(UiCommand.Restart) },
                Modifier.fillMaxWidth().heightIn(min = if (short) 58.dp else 68.dp),
                ButtonStyle.Primary,
            )

            // Share Score + Menu row
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GameButton(
                    strings.t("shareScore"),
                    { onCommand(UiCommand.ShareScore) },
                    Modifier.weight(1f).fillMaxHeight(),
                    ButtonStyle.Blue,
                )
                GameButton(
                    strings.t("menu"),
                    { onCommand(UiCommand.GoToMenu) },
                    Modifier.weight(0.8f).fillMaxHeight(),
                    ButtonStyle.Secondary,
                )
            }
        }
    }
}

/** `.mission.done.achievement`: a gold mission card with the done check, ink text and the reward. */
@Composable
private fun AchievementLine(line: String, reward: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(BirdyColors.Gold, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameIcon("check", size = 17.dp, modifier = Modifier.padding(end = 4.dp))
        RichText(line, Modifier.weight(1f).padding(end = 8.dp), size = 14.sp, font = displayFont())
        InkText("+$reward", size = 15.sp)
    }
}

@Composable
private fun NextUnlockBar(text: String, percent: Int, ready: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .heightIn(min = MinTouchTarget)
            .background(BirdyColors.Gold, RoundedCornerShape(10.dp))
            .clickable(enabled = ready, role = Role.Button, onClick = onClick)
            .padding(10.dp, 6.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            RichText(text, size = 14.sp, font = displayFont(), center = true)
            ProgressBar(percent, Modifier.fillMaxWidth().padding(top = 4.dp), height = 8.dp, fill = BirdyColors.White, track = BirdyColors.Ink.copy(alpha = 0.3f))
        }
    }
}
