package de.robinrehbein.birdy.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import de.robinrehbein.birdy.ui.LocalReducedMotion
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import de.robinrehbein.birdy.ui.ModalPadding
import de.robinrehbein.birdy.ui.InkText
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.AchievementsUi
import de.robinrehbein.birdy.game.MissionUi
import de.robinrehbein.birdy.game.StartMenuUi
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.meta.LeagueStanding
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.platform.RewardKind
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.ButtonStyle
import de.robinrehbein.birdy.ui.GameButton
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.Heading
import de.robinrehbein.birdy.ui.IconStyle
import de.robinrehbein.birdy.ui.OutlinedText
import de.robinrehbein.birdy.ui.Panel
import de.robinrehbein.birdy.ui.ProgressBar
import de.robinrehbein.birdy.ui.RichText
import de.robinrehbein.birdy.ui.Scrim
import de.robinrehbein.birdy.ui.bodyFont
import de.robinrehbein.birdy.ui.displayFont

/** index.html `.privacy-link` target. */
const val PRIVACY_URL = "https://robinrehbein.github.io/birdy/privacy/"

private val ICON_PREFIX = Regex("^\\[\\w+\\]\\s*")

/**
 * Decluttered hero start menu: keeps the central 3/4-front 3D bird completely unobstructed,
 * with a pulsing PLAY CTA, contextual Gift / Daily Box / Start-Boost pills, and compact icon
 * badges with notification dots for Shop, Missions, Weekly League, and Achievements.
 */
@Composable
fun StartMenuScreen(
    ui: StartMenuUi,
    walletCoins: Int,
    walletBump: Int,
    strings: Strings,
    shortScreen: Boolean,
    onCommand: (UiCommand) -> Unit,
    modifier: Modifier = Modifier,
    league: LeagueStanding? = null,
    achievements: AchievementsUi = AchievementsUi(),
) {
    val frame = de.robinrehbein.birdy.ui.rememberMenuFrameReporter(de.robinrehbein.birdy.game.Menu.Start, onCommand)

    Box(
        modifier
            .fillMaxSize()
            .then(frame.root)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClickLabel = strings.t("play"),
            ) { onCommand(UiCommand.Play) },
    ) {
        // Top hero header
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 56.dp).then(frame.title),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TitleHeading(
                Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        onCommand(UiCommand.TitleTap)
                    }
                },
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .background(BirdyColors.Ink.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .border(2.dp, BirdyColors.Ink, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                ) {
                    OutlinedText("${strings.t("best")}: ${ui.best}", size = 16.sp, thickness = 1.5.dp, down = 1.5.dp)
                }
                if (!ui.firstRuns && league != null) {
                    Box(
                        Modifier
                            .background(BirdyColors.Gold, RoundedCornerShape(50))
                            .border(2.dp, BirdyColors.Ink, RoundedCornerShape(50))
                            .clickable(role = Role.Button) { onCommand(UiCommand.OpenLeague(true)) }
                            .semantics { contentDescription = "${cleanLabel(strings.t("leagueTitle"))} #${league.playerRank}" }
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        OutlinedText("#${league.playerRank}", Modifier.clearAndSetSemantics {}, size = 16.sp, thickness = 1.5.dp, down = 1.5.dp)
                    }
                }
            }
        }

        // Airy bottom action dock leaving the center bird clear
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 380.dp)
                .padding(start = 16.dp, end = 16.dp, bottom = if (shortScreen) 14.dp else 22.dp)
                .then(frame.panel)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (ui.firstRuns) {
                Panel(Modifier.fillMaxWidth(), padH = 16.dp, padV = 14.dp) {
                    RichText(strings.t("howto"), size = 14.sp, font = bodyFont(), center = true)
                    RichText("${strings.t("legend")} · ${strings.t("legendShield")}", Modifier.padding(top = 6.dp), size = 12.sp, center = true)
                }
            } else {
                // Contextual Gift / Daily Box / Start-Boost pills
                val hasActionPills = ui.giftLabel != null || ui.dailyBoxAd != null || ui.startBoostAd != null
                if (hasActionPills) {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (ui.giftLabel != null) {
                            GameButton(
                                ui.giftLabel,
                                { onCommand(UiCommand.ClaimGift) },
                                Modifier.fillMaxWidth(),
                                ButtonStyle.Gift,
                            )
                        }
                        if (ui.dailyBoxAd != null || ui.startBoostAd != null) {
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ui.dailyBoxAd?.let { boxBtn ->
                                    GameButton(
                                        boxBtn.label,
                                        { onCommand(UiCommand.RequestRewardedAd(RewardKind.DailyBox)) },
                                        Modifier.weight(1f).fillMaxHeight(),
                                        ButtonStyle.Purple,
                                        enabled = boxBtn.enabled,
                                    )
                                }
                                ui.startBoostAd?.let { boostBtn ->
                                    GameButton(
                                        if (ui.startBoostArmed) "✓ [magnet]" else boostBtn.label,
                                        { onCommand(UiCommand.RequestRewardedAd(RewardKind.StartBoost)) },
                                        Modifier.weight(1f).fillMaxHeight(),
                                        if (ui.startBoostArmed) ButtonStyle.Secondary else ButtonStyle.Blue,
                                        enabled = boostBtn.enabled && !ui.startBoostArmed,
                                        description = if (ui.startBoostArmed) "✓ " + cleanLabel(boostBtn.label) else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Prominent pulsing PLAY CTA
            val playScale = if (LocalReducedMotion.current) 1f else playPulse()
            GameButton(
                strings.t("play"),
                { onCommand(UiCommand.Play) },
                Modifier.fillMaxWidth().graphicsLayer { scaleX = playScale; scaleY = playScale },
                ButtonStyle.Primary,
            )

            // Compact 4-icon navigation dock with notification dots
            val doneMissions = ui.missions.count { it.done }
            val totalMissions = ui.missions.size
            val missionsDot = ui.missions.any { !it.done || it.isNew }
            val leagueDot = league?.pendingReward != null

            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DockBadge(
                    icon = "bird",
                    label = cleanLabel(strings.t("shop")),
                    badgeText = null,
                    showDot = ui.dailyBoxAd != null,
                    newLabel = strings.t("a11yNew"),
                    accent = BirdyColors.Green,
                    onClick = { onCommand(UiCommand.OpenShop(true)) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                if (!ui.firstRuns) {
                    DockBadge(
                        icon = "check",
                        label = cleanLabel(strings.t("missions")),
                        badgeText = if (totalMissions > 0) "$doneMissions/$totalMissions" else null,
                        showDot = missionsDot,
                    newLabel = strings.t("a11yNew"),
                        accent = BirdyColors.Orange,
                        onClick = { onCommand(UiCommand.OpenMissions(true)) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    DockBadge(
                        icon = "trophy",
                        label = cleanLabel(strings.t("leagueTitle")),
                        badgeText = league?.let { "#${it.playerRank}" },
                        showDot = leagueDot,
                    newLabel = strings.t("a11yNew"),
                        accent = BirdyColors.Gold,
                        onClick = { onCommand(UiCommand.OpenLeague(true)) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                DockBadge(
                    icon = "star",
                    label = cleanLabel(strings.t("achievements")),
                    badgeText = if (achievements.list.isNotEmpty()) "${achievements.doneCount}/${achievements.list.size}" else null,
                    showDot = false,
                    newLabel = strings.t("a11yNew"),
                    accent = BirdyColors.Purple,
                    onClick = { onCommand(UiCommand.OpenAchievements(true)) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun playPulse(): Float {
    val pulse = rememberInfiniteTransition(label = "playPulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.032f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "playScale",
    )
    return scale
}

@Composable
private fun DockBadge(
    icon: String,
    label: String,
    badgeText: String?,
    showDot: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    newLabel: String,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (showDot) stateDescription = newLabel },
    ) {
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(BirdyColors.Ink, shape))
        Column(
            Modifier
                .fillMaxSize()
                .background(BirdyColors.Panel, shape)
                .border(3.dp, BirdyColors.Ink, shape)
                .padding(horizontal = 4.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            GameIcon(icon, size = 24.dp, style = IconStyle.Badge)
            val singleWord = !label.contains(' ') && !label.contains('\n')
            BasicText(
                label,
                maxLines = if (singleWord) 1 else 2,
                softWrap = !singleWord,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 10.sp, stepSize = 0.5.sp),
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = displayFont(),
                    lineHeight = 11.sp,
                    color = BirdyColors.Ink,
                    textAlign = TextAlign.Center,
                ),
            )
            if (badgeText != null) {
                Box(
                    Modifier
                        .background(accent.copy(alpha = 0.25f), RoundedCornerShape(50))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    BasicText(
                        badgeText,
                        maxLines = 1,
                        style = TextStyle(fontFamily = bodyFont(), fontSize = 10.sp, color = BirdyColors.Ink),
                    )
                }
            }
        }
        if (showDot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(12.dp)
                    .background(BirdyColors.Danger, CircleShape)
                    .border(2.dp, BirdyColors.Ink, CircleShape),
            )
        }
    }
}

@Composable
internal fun MissionsModal(
    missions: List<MissionUi>,
    streakLabel: String?,
    strings: Strings,
    onDismiss: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().clickable(source, indication = null, onClickLabel = strings.t("back")) { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Scrim(Modifier.fillMaxSize())
        Panel(
            Modifier
                .padding(ModalPadding)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            padV = 18.dp,
        ) {
            Heading(strings.t("missions"), Modifier.padding(bottom = 10.dp), size = 30.sp)
            if (streakLabel != null) {
                RichText(
                    streakLabel,
                    Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    size = 15.sp,
                    color = BirdyColors.Orange,
                    font = displayFont(),
                    center = true,
                )
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (m in missions) MissionRow(m)
            }
            GameButton(strings.t("back"), onDismiss, Modifier.fillMaxWidth(), ButtonStyle.Secondary)
        }
    }
}

/** `.menu-title h1`: "Bir" gold + "dy" green, 56px, `0 4px / 3px` ink outline. */
@Composable
private fun TitleHeading(modifier: Modifier = Modifier) {
    OutlinedText(
        buildAnnotatedString {
            withStyle(SpanStyle(color = BirdyColors.Gold)) { append("Bir") }
            withStyle(SpanStyle(color = BirdyColors.Green)) { append("dy") }
        },
        modifier.padding(bottom = 4.dp),
        size = 56.sp,
        thickness = 3.dp,
        down = 4.dp,
    )
}

@Composable
internal fun MissionRow(m: MissionUi, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .background(if (m.done) BirdyColors.MissionDone else BirdyColors.PanelInset, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (m.done) GameIcon("check", size = 16.dp, modifier = Modifier.padding(end = 4.dp))
            RichText(m.text, Modifier.weight(1f).padding(end = 8.dp), size = 14.sp)
            InkText("+${m.reward}", size = 15.sp)
        }
        ProgressBar(m.percent, Modifier.fillMaxWidth())
    }
}

internal fun cleanLabel(raw: String): String = raw.replace(ICON_PREFIX, "").trim()
