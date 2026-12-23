package de.robinrehbein.birdy.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import de.robinrehbein.birdy.ui.LocalReducedMotion
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.CoinIcon
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.IconStyle
import de.robinrehbein.birdy.ui.OutlinedText
import de.robinrehbein.birdy.ui.RichText
import de.robinrehbein.birdy.ui.displayFont

/**
 * In-run HUD: top-left Pause button + glowing Combo/FEVER badge, top-center Score + sleek
 * Zone Progress bar + record countdown, top-right Coins + active power pills, bottom LaneDots.
 */
@Composable
fun HudScreen(
    state: UiState,
    strings: Strings,
    onCommand: (UiCommand) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        // Top-left: Pause chip + Combo/Fever badge
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (state.mode == GameMode.Playing && !state.paused) {
                PauseChip(strings.t("a11yPause"), onClick = { onCommand(UiCommand.SetPaused(true)) })
            }
            if (state.comboMultiplier > 1 || state.feverActive) {
                ComboFeverBadge(state.comboMultiplier, state.feverActive, strings)
            }
        }

        // Top-center: score + sleek Zone Progress bar + record countdown
        val scoreSize = (maxWidth.value * 0.10f).coerceIn(46f, 76f)
        val reducedMotion = LocalReducedMotion.current
        val pop = remember { Animatable(1f) }
        LaunchedEffect(state.scorePop) {
            if (state.scorePop > 0 && !reducedMotion) {
                pop.snapTo(1.25f)
                pop.animateTo(1f, tween(200, easing = LinearOutSlowInEasing))
            }
        }
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedText(
                state.score.toString(),
                Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                size = scoreSize.sp,
                thickness = 3.dp,
            )
            ZoneProgressBar(state.zone, state.zoneProgress, strings)
            state.recordHint?.let { hint ->
                RichText(
                    hint,
                    Modifier
                        .padding(top = 2.dp)
                        .background(BirdyColors.Ink.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    size = 16.sp,
                    color = BirdyColors.White,
                    font = displayFont(),
                    center = true,
                )
            }
        }

        // Top-right: run coins with bump + active power-up pills
        val coinPop = remember { Animatable(1f) }
        LaunchedEffect(state.coinBump) {
            if (state.coinBump > 0 && !reducedMotion) {
                coinPop.snapTo(1.26f)
                coinPop.animateTo(1f, tween(220, easing = LinearOutSlowInEasing))
            }
        }
        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 20.dp, end = 20.dp)
                .graphicsLayer { scaleX = coinPop.value; scaleY = coinPop.value },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CoinIcon(24.dp)
            OutlinedText(state.runCoins.toString(), size = 28.sp, thickness = 2.dp)
        }
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 64.dp, end = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (p in PowerType.entries) {
                val i = p.ordinal
                if (state.powerActive.getOrElse(i) { false }) {
                    PowerPill(p, state.power.getOrElse(i) { 0f }, state.powerEnding.getOrElse(i) { false })
                }
            }
        }

        LaneDots(state.lane, Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

@Composable
private fun PauseChip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.size(44.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    ) {
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(BirdyColors.Ink, shape))
        Box(
            Modifier
                .matchParentSize()
                .background(BirdyColors.Panel.copy(alpha = 0.94f), shape)
                .border(3.dp, BirdyColors.Ink, shape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(18.dp)) {
                val barW = size.width * 0.28f
                val barH = size.height * 0.78f
                val top = (size.height - barH) / 2f
                val r = CornerRadius(3.dp.toPx())
                drawRoundRect(BirdyColors.Ink, Offset(size.width * 0.14f, top), Size(barW, barH), r)
                drawRoundRect(BirdyColors.Ink, Offset(size.width * 0.58f, top), Size(barW, barH), r)
            }
        }
    }
}

@Composable
private fun ZoneProgressBar(zone: Int, progress: Float, strings: Strings) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(200), label = "zoneProgress")
    val pct = (animated * 100).toInt()
    val shape = RoundedCornerShape(50)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        OutlinedText(
            strings.t("zoneProgress", mapOf("n" to zone + 1, "pct" to pct)),
            size = 11.sp,
            thickness = 1.dp,
            down = 1.dp,
            color = BirdyColors.White,
        )
        Box(
            Modifier
                .width(126.dp)
                .height(8.dp)
                .background(BirdyColors.Ink.copy(alpha = 0.55f), shape)
                .border(1.5.dp, BirdyColors.Ink, shape)
                .padding(1.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated.coerceAtLeast(0.04f))
                    .background(
                        Brush.horizontalGradient(listOf(BirdyColors.Gold, BirdyColors.Green)),
                        shape,
                    ),
            )
        }
    }
}

@Composable
private fun ComboFeverBadge(multiplier: Int, feverActive: Boolean, strings: Strings) {
    val feverScale = if (LocalReducedMotion.current) 1f else feverPulse(feverActive)
    val shape = RoundedCornerShape(50)
    val bg = if (feverActive) {
        Brush.horizontalGradient(listOf(BirdyColors.FeverOrange, BirdyColors.FeverGold))
    } else {
        Brush.horizontalGradient(listOf(BirdyColors.Gold, BirdyColors.Gold))
    }
    val text = if (feverActive) {
        "${strings.t("fever")} ×$multiplier"
    } else {
        strings.t("comboX", mapOf("n" to multiplier))
    }
    Box(
        Modifier
            .graphicsLayer { scaleX = feverScale; scaleY = feverScale }
            .background(bg, shape)
            .border(2.5.dp, BirdyColors.Ink, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        OutlinedText(text, size = 14.sp, thickness = 1.5.dp, down = 1.5.dp, color = BirdyColors.White)
    }
}

@Composable
private fun feverPulse(active: Boolean): Float {
    val pulse = rememberInfiniteTransition(label = "fever")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 1.08f else 1f,
        animationSpec = infiniteRepeatable(tween(340), RepeatMode.Reverse),
        label = "feverScale",
    )
    return scale
}

@Composable
private fun PowerPill(power: PowerType, remaining: Float, ending: Boolean) {
    val barColor = when (power) {
        PowerType.Star -> BirdyColors.Gold
        PowerType.Magnet -> BirdyColors.Danger
        PowerType.Mini -> BirdyColors.Purple
        PowerType.Shield -> BirdyColors.RealMoney
    }
    if (!power.timed) {
        // Stays until used: an icon chip in the power-up's colour, no timer bar.
        Box(
            Modifier
                .padding(vertical = 2.dp)
                .background(BirdyColors.Ink.copy(alpha = 0.65f), RoundedCornerShape(50))
                .border(2.5.dp, barColor, RoundedCornerShape(50))
                .padding(6.dp),
        ) {
            GameIcon(power.icon, size = 26.dp, style = IconStyle.Sticker)
        }
        return
    }
    Row(
        Modifier
            .padding(vertical = 2.dp)
            .alpha(if (ending && (LocalReducedMotion.current || blinkOff())) 0.45f else 1f)
            .background(BirdyColors.Ink.copy(alpha = 0.65f), RoundedCornerShape(50))
            .padding(start = 4.dp, top = 3.dp, bottom = 3.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameIcon(power.icon, size = 20.dp)
        Box(Modifier.width(54.dp).height(8.dp).background(BirdyColors.White.copy(alpha = 0.3f), RoundedCornerShape(4.dp))) {
            Box(
                Modifier
                    .fillMaxWidth(remaining.coerceIn(0f, 1f))
                    .height(8.dp)
                    .background(barColor, RoundedCornerShape(4.dp)),
            )
        }
    }
}

/**
 * `#lanes`: three lane pills (11x16, radius 5, 2px ink border) in a plum capsule; the bird's
 * lane is gold and smoothly bounces to 22 tall, bottom-aligned.
 */
@Composable
fun LaneDots(lane: Int, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(BirdyColors.Ink.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 0..2) {
            val on = i == lane
            val pillHeight by animateDpAsState(if (on) 22.dp else 16.dp, if (LocalReducedMotion.current) snap() else tween(120), label = "laneDot$i")
            val shape = RoundedCornerShape(5.dp)
            Box(
                Modifier
                    .width(11.dp)
                    .height(pillHeight)
                    .background(if (on) BirdyColors.Gold else BirdyColors.White.copy(alpha = 0.45f), shape)
                    .border(2.dp, BirdyColors.Ink, shape),
            )
        }
    }
}

/** `.power.ending`: `blink 0.25s steps(2)`: half of every 0.25 s period at 35 % opacity. */
@Composable
private fun blinkOff(): Boolean {
    val t = rememberInfiniteTransition(label = "blink")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(250, easing = LinearEasing)), label = "blink")
    return v >= 0.5f
}
