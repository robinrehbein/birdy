package de.robinrehbein.birdy.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import de.robinrehbein.birdy.ui.MinTouchTarget
import de.robinrehbein.birdy.ui.ModalPadding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.ButtonStyle
import de.robinrehbein.birdy.ui.GameButton
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.Heading
import de.robinrehbein.birdy.ui.OutlinedText
import de.robinrehbein.birdy.ui.Panel
import de.robinrehbein.birdy.ui.Scrim
import de.robinrehbein.birdy.ui.TextLink
import de.robinrehbein.birdy.ui.bodyFont
import de.robinrehbein.birdy.ui.displayFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Settings modal: Sound toggle, Reminders toggle, 10-language selector,
 * privacy summary, ad-age settings, and UMP ad-privacy entry point.
 */
@Composable
fun SettingsModal(
    state: UiState,
    strings: Strings,
    onCommand: (UiCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .clickable(source, indication = null, onClickLabel = strings.t("back")) { onCommand(UiCommand.OpenSettings(false)) },
        contentAlignment = Alignment.Center,
    ) {
        Scrim(Modifier.fillMaxSize())
        val maxH = minOf(maxHeight * 0.86f, 680.dp)
        Panel(
            Modifier
                .padding(ModalPadding)
                .heightIn(max = maxH)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            padV = 18.dp,
        ) {
            Heading(strings.t("settings"), Modifier.padding(bottom = 12.dp), size = 32.sp)

            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Quick audio & reminders row
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleTile(
                        icon = if (state.muted) "mute" else "sound",
                        label = strings.t(if (state.muted) "muteOff" else "muteOn"),
                        active = !state.muted,
                        stateLabel = strings.t(if (state.muted) "stateOff" else "stateOn"),
                        onClick = { onCommand(UiCommand.SetMuted(!state.muted)) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    ToggleTile(
                        icon = "gift",
                        label = strings.t(if (state.remindersOn) "remindOn" else "remindOff"),
                        active = state.remindersOn,
                        stateLabel = strings.t(if (state.remindersOn) "stateOn" else "stateOff"),
                        onClick = { onCommand(UiCommand.SetReminders(!state.remindersOn)) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }

                val motionState = strings.t(if (state.reducedMotion) "stateOn" else "stateOff")
                ToggleTile(
                    icon = "sparkle",
                    label = "${strings.t("reducedMotion")}: $motionState",
                    active = state.reducedMotion,
                    stateLabel = motionState,
                    description = strings.t("reducedMotion"),
                    onClick = { onCommand(UiCommand.SetReducedMotion(!state.reducedMotion)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                // 10-language picker
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(BirdyColors.PanelInset, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BasicText(
                        strings.t("language"),
                        style = TextStyle(fontFamily = displayFont(), fontSize = 15.sp, color = BirdyColors.Orange),
                    )
                    for (pair in Lang.entries.chunked(2)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (lang in pair) {
                                LanguageChip(
                                    lang = lang,
                                    selected = state.lang == lang,
                                    onClick = { onCommand(UiCommand.SetLang(lang)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                }

                // Privacy & Ad controls
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(BirdyColors.PanelInset, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BasicText(
                        strings.t("privacySummary"),
                        style = TextStyle(fontFamily = bodyFont(), fontSize = 12.sp, color = BirdyColors.Ink),
                    )
                    BasicText(
                        strings.t("adFrequencyNote"),
                        style = TextStyle(fontFamily = bodyFont(), fontSize = 11.sp, color = BirdyColors.Ink.copy(alpha = 0.78f)),
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp).height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GameButton(
                            strings.t("adAgeSettings"),
                            { onCommand(UiCommand.AdAgeSettings) },
                            Modifier.weight(1f).fillMaxHeight(),
                            ButtonStyle.Blue,
                        )
                        if (state.start.adPrivacy) {
                            GameButton(
                                strings.t("adPrivacy"),
                                { onCommand(UiCommand.AdPrivacy) },
                                Modifier.weight(1f).fillMaxHeight(),
                                ButtonStyle.Purple,
                            )
                        }
                    }
                    val uri = LocalUriHandler.current
                    Box(Modifier.fillMaxWidth().padding(top = 2.dp), contentAlignment = Alignment.Center) {
                        TextLink(strings.t("privacy"), { runCatching { uri.openUri(PRIVACY_URL) } }, size = 13f)
                    }
                }
            }

            GameButton(
                strings.t("back"),
                { onCommand(UiCommand.OpenSettings(false)) },
                Modifier.fillMaxWidth().padding(top = 12.dp),
                ButtonStyle.Secondary,
            )
        }
    }
}

@Composable
private fun ToggleTile(
    icon: String,
    label: String,
    active: Boolean,
    stateLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = if (active) BirdyColors.MissionDone else BirdyColors.PanelInset
    Box(
        modifier
            .heightIn(min = MinTouchTarget)
            .toggleable(value = active, role = Role.Switch) { onClick() }
            .semantics {
                stateDescription = stateLabel
                if (description != null) contentDescription = description
            },
        propagateMinConstraints = true,
    ) {
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(BirdyColors.Ink, shape))
        Row(
            Modifier
                .fillMaxWidth()
                .background(bg, shape)
                .border(3.dp, BirdyColors.Ink, shape)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GameIcon(icon, size = 22.dp, modifier = Modifier.alpha(if (active) 1f else 0.55f))
            BasicText(
                label,
                // With a description the visible "name: state" would be read twice.
                modifier = if (description != null) Modifier.clearAndSetSemantics {} else Modifier,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = displayFont(), fontSize = 13.sp, color = BirdyColors.Ink),
            )
        }
    }
}

@Composable
private fun LanguageChip(
    lang: Lang,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    val bg = if (selected) BirdyColors.Orange else BirdyColors.Panel
    Row(
        modifier
            .heightIn(min = MinTouchTarget)
            .background(bg, shape)
            .border(if (selected) 3.dp else 2.dp, BirdyColors.Ink, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(
            lang.nativeName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                fontFamily = bodyFont(),
                fontSize = 13.sp,
                color = if (selected) BirdyColors.White else BirdyColors.Ink,
                textAlign = TextAlign.Start,
            ),
        )
        if (selected) {
            // The radio button state already says "selected".
            OutlinedText("✓", Modifier.clearAndSetSemantics {}, size = 13.sp, thickness = 1.dp, down = 1.dp, color = BirdyColors.White)
        }
    }
}

/** Crisp 8-tooth gear vector icon matching Birdy's ink-outlined badge aesthetic. */
@Composable
fun GearIcon(size: Dp = 24.dp, color: Color = BirdyColors.Ink, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.42f
        val toothR = this.size.minDimension * 0.11f
        for (i in 0 until 8) {
            val angle = (i * 45.0) * PI / 180.0
            val tx = cx + (outerR * 0.85f) * cos(angle).toFloat()
            val ty = cy + (outerR * 0.85f) * sin(angle).toFloat()
            drawCircle(color, radius = toothR, center = Offset(tx, ty))
        }
        drawCircle(color, radius = outerR * 0.72f, center = Offset(cx, cy))
        drawCircle(BirdyColors.Panel, radius = outerR * 0.34f, center = Offset(cx, cy))
        drawCircle(color, radius = outerR * 0.34f, center = Offset(cx, cy), style = Stroke(1.8f))
    }
}
