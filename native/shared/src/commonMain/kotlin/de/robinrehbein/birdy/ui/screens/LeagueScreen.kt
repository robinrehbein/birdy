package de.robinrehbein.birdy.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.LeagueEntry
import de.robinrehbein.birdy.meta.LeagueStanding
import de.robinrehbein.birdy.meta.LeagueTier
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.ButtonStyle
import de.robinrehbein.birdy.ui.GameButton
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.Heading
import de.robinrehbein.birdy.ui.OutlinedText
import de.robinrehbein.birdy.ui.Panel
import de.robinrehbein.birdy.ui.RichText
import de.robinrehbein.birdy.ui.Scrim
import de.robinrehbein.birdy.ui.bodyFont
import de.robinrehbein.birdy.ui.displayFont
import de.robinrehbein.birdy.ui.toComposeColor

/**
 * Weekly League modal: displays the current division tier, days remaining,
 * promotion/demotion zones, 10-player leaderboard, and claimable weekly coin reward.
 */
@Composable
fun LeagueScreen(
    standing: LeagueStanding?,
    strings: Strings,
    onCommand: (UiCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .clickable(source, indication = null) { onCommand(UiCommand.OpenLeague(false)) },
        contentAlignment = Alignment.Center,
    ) {
        Scrim(Modifier.fillMaxSize())
        val listMax = if (standing?.pendingReward != null) {
            minOf(maxHeight * 0.44f, 360.dp)
        } else {
            minOf(maxHeight * 0.56f, 440.dp)
        }
        Panel(
            Modifier
                .padding(16.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            padV = 18.dp,
        ) {
            Heading(strings.t("leagueTitle"), Modifier.padding(bottom = 8.dp), size = 30.sp)

            if (standing != null) {
                val tierColor = standing.tier.colorHex.toComposeColor()
                val tierKey = tierStringKey(standing.tier)
                // Tier banner
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .background(tierColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .border(2.5.dp, BirdyColors.Ink, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameIcon("trophy", size = 24.dp)
                        Column {
                            OutlinedText(strings.t(tierKey), size = 18.sp, color = BirdyColors.White, thickness = 2.dp, down = 2.dp)
                            if (standing.tier.promotionSlots > 0) {
                                BasicText(
                                    strings.t("leaguePromote", mapOf("n" to standing.tier.promotionSlots)),
                                    style = TextStyle(fontFamily = bodyFont(), fontSize = 12.sp, color = BirdyColors.Ink),
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        OutlinedText("#${standing.playerRank}", size = 20.sp, color = BirdyColors.Gold, thickness = 2.dp, down = 2.dp)
                        BasicText(
                            "${standing.daysLeft}d",
                            style = TextStyle(fontFamily = bodyFont(), fontSize = 12.sp, color = BirdyColors.Ink.copy(alpha = 0.8f)),
                        )
                    }
                }

                // Pending weekly reward banner
                val reward = standing.pendingReward
                if (reward != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .background(BirdyColors.Gold.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                            .border(2.5.dp, BirdyColors.Ink, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RichText(
                            "#${reward.finalRank} · ${strings.t(tierStringKey(reward.previousTier))} → ${strings.t(tierStringKey(reward.nextTier))}",
                            size = 13.sp,
                            font = displayFont(),
                            center = true,
                        )
                        if (reward.coins > 0) {
                            RichText(
                                strings.t("leagueReward", mapOf("n" to reward.coins)),
                                size = 14.sp,
                                font = displayFont(),
                                center = true,
                            )
                        }
                        GameButton(
                            strings.t("leagueClaim", mapOf("n" to reward.coins)),
                            { onCommand(UiCommand.ClaimLeagueReward) },
                            Modifier.fillMaxWidth(),
                            ButtonStyle.Gift,
                        )
                    }
                }

                // Leaderboard rows
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = listMax)
                        .padding(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(standing.entries, key = { _, e -> e.id }) { index, entry ->
                        val rank = index + 1
                        val promo = standing.tier.promotionSlots > 0 && rank <= standing.tier.promotionSlots
                        val demote = standing.tier.demotionSlots > 0 && rank > standing.groupSize - standing.tier.demotionSlots
                        LeagueRow(rank, entry, promo, demote, strings.lang.value)
                    }
                }
            }

            GameButton(
                strings.t("back"),
                { onCommand(UiCommand.OpenLeague(false)) },
                Modifier.fillMaxWidth(),
                ButtonStyle.Secondary,
            )
        }
    }
}

@Composable
private fun LeagueRow(rank: Int, entry: LeagueEntry, promo: Boolean, demote: Boolean, lang: Lang) {
    val bg = when {
        entry.isPlayer -> BirdyColors.Gold
        promo -> BirdyColors.MissionDone
        demote -> BirdyColors.Danger.copy(alpha = 0.16f)
        else -> BirdyColors.PanelInset
    }
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(bg, shape)
            .then(if (entry.isPlayer) Modifier.border(2.5.dp, BirdyColors.Ink, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val rankColor = when {
            rank == 1 -> BirdyColors.Gold
            promo -> BirdyColors.Green
            demote -> BirdyColors.Danger
            else -> BirdyColors.Ink
        }
        Box(Modifier.widthIn(min = 32.dp)) {
            OutlinedText(
                "$rank.",
                size = 15.sp,
                color = if (entry.isPlayer) BirdyColors.White else rankColor,
                thickness = if (entry.isPlayer) 1.5.dp else 0.dp,
                down = 1.dp,
            )
        }
        val label = if (entry.isPlayer) "★ ${playerDisplayName(lang)}" else entry.name
        BasicText(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            style = TextStyle(
                fontFamily = if (entry.isPlayer) displayFont() else bodyFont(),
                fontSize = 14.sp,
                color = BirdyColors.Ink,
            ),
        )
        OutlinedText(
            entry.score.toString(),
            size = 16.sp,
            color = BirdyColors.White,
            thickness = 1.5.dp,
            down = 1.dp,
            align = TextAlign.End,
        )
    }
}

internal fun playerDisplayName(lang: Lang): String = when (lang) {
    Lang.DE -> "Du"
    Lang.EN -> "You"
    Lang.ES -> "Tú"
    Lang.PT -> "Você"
    Lang.FR -> "Toi"
    Lang.IT -> "Tu"
    Lang.TR -> "Sen"
    Lang.ID -> "Kamu"
    Lang.JA -> "あなた"
    Lang.KO -> "나"
}

internal fun tierStringKey(tier: LeagueTier): String = when (tier) {
    LeagueTier.Bronze -> "leagueBronze"
    LeagueTier.Silver -> "leagueSilver"
    LeagueTier.Gold -> "leagueGold"
    LeagueTier.Diamond -> "leagueDiamond"
    LeagueTier.Master -> "leagueMaster"
}
