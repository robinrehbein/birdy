package de.robinrehbein.birdy.ui.screens

import de.robinrehbein.birdy.ui.LocalReducedMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import de.robinrehbein.birdy.game.HandUi
import de.robinrehbein.birdy.game.PopupUi
import de.robinrehbein.birdy.game.TapFxUi
import de.robinrehbein.birdy.game.ToastUi
import de.robinrehbein.birdy.game.ZoneBannerUi
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.OutlinedText
import de.robinrehbein.birdy.ui.RichText

/** One-line toast banner (`#toast`, main-b.md §14). Visible 2.2s per queued message. */
@Composable
fun ToastOverlay(toast: ToastUi?, modifier: Modifier = Modifier) {
    if (toast == null) return
    val enter = (toast.age / 0.2f).coerceIn(0f, 1f)
    val fadeAlpha = when {
        toast.age < 0.2f -> enter
        toast.age > 1.95f -> ((2.2f - toast.age) / 0.25f).coerceIn(0f, 1f)
        else -> 1f
    }
    val slideY = if (LocalReducedMotion.current) 0.dp else (-12f * (1f - enter) * (1f - enter)).dp
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = 132.dp, start = 20.dp, end = 20.dp)
            .offset(y = slideY)
            .alpha(fadeAlpha),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .background(BirdyColors.Ink.copy(alpha = 0.90f), shape)
                .border(2.dp, BirdyColors.Gold.copy(alpha = 0.8f), shape)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            RichText(toast.text, color = BirdyColors.White, size = 16.sp, center = true)
        }
    }
}

/** Ghost-hand tutorial overlay (main-b.md §9): tap at the bird, or a sideways swipe from it. [x]/[y] are screen fractions. */
@Composable
fun TutorialHandOverlay(hand: HandUi?, sizeOf: androidx.compose.ui.unit.DpSize, modifier: Modifier = Modifier) {
    if (hand == null) return
    Box(modifier.fillMaxSize()) {
        Box(Modifier.offset(sizeOf.width * (hand.x + hand.dx) - 24.dp, sizeOf.height * hand.y - 24.dp).alpha(hand.alpha)) {
            GameIcon("hand", size = 48.dp, style = de.robinrehbein.birdy.ui.IconStyle.Sticker)
        }
        if (hand.label.isNotEmpty()) {
            // `#hand .label`: plum 75 % pill, 18px, `0 2px 0` ink shadow, centred under the hand.
            Box(
                Modifier.offset(sizeOf.width * hand.x - 150.dp, sizeOf.height * hand.y + 30.dp).width(300.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    Modifier
                        .background(BirdyColors.Ink.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    RichText(
                        hand.label, size = 18.sp, color = BirdyColors.White, outline = BirdyColors.Ink,
                        outlineWidth = 0.dp, shadowDown = 2.dp, font = de.robinrehbein.birdy.ui.displayFont(), center = true,
                    )
                }
            }
        }
    }
}

/** "Knapp!" near-miss popup (`#popup`, 0.8s float-up, pop-in scale, clamped inside screen edges). */
@Composable
fun PopupOverlay(popup: PopupUi?, sizeOf: androidx.compose.ui.unit.DpSize, modifier: Modifier = Modifier) {
    if (popup == null) return
    val progress = (popup.age / 0.8f).coerceIn(0f, 1f)
    val fadeAlpha = if (progress < 0.65f) 1f else ((1f - progress) / 0.35f).coerceIn(0f, 1f)
    val reducedMotion = LocalReducedMotion.current
    val popScale = when {
        reducedMotion -> 1f
        progress < 0.12f -> 0.72f + (progress / 0.12f) * 0.44f
        progress < 0.28f -> 1.16f - ((progress - 0.12f) / 0.16f) * 0.16f
        else -> 1f
    }
    val boxW = 240.dp
    val clampedX = (sizeOf.width * popup.x - boxW / 2).coerceIn(8.dp, (sizeOf.width - boxW - 8.dp).coerceAtLeast(8.dp))
    val floatY = sizeOf.height * popup.y - (if (reducedMotion) 0f else progress * 42f).dp
    val isFever = popup.text.contains("×3") || popup.text.contains("×5")
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset(clampedX, floatY)
                .width(boxW)
                .graphicsLayer { scaleX = popScale; scaleY = popScale; alpha = fadeAlpha },
            contentAlignment = Alignment.Center,
        ) {
            OutlinedText(
                popup.text,
                size = if (isFever) 22.sp else 20.sp,
                color = if (isFever) BirdyColors.FeverGold else BirdyColors.Popup,
                thickness = 2.dp,
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Zone-change banner (`#zone-banner`, 2.4s in/hold/out), anchored in the upper third clear of pipes. */
@Composable
fun ZoneBannerOverlay(banner: ZoneBannerUi?, modifier: Modifier = Modifier) {
    if (banner == null) return
    val enter = (banner.age / 0.28f).coerceIn(0f, 1f)
    val fadeAlpha = when {
        banner.age < 0.28f -> enter
        banner.age > 2.1f -> ((2.4f - banner.age) / 0.3f).coerceIn(0f, 1f)
        else -> 1f
    }
    val slideY = if (LocalReducedMotion.current) 0.dp else (-18f * (1f - enter) * (1f - enter)).dp
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
            .alpha(fadeAlpha)
            .padding(top = 124.dp)
            .offset(y = slideY),
        contentAlignment = Alignment.TopCenter,
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier
                .background(BirdyColors.Ink.copy(alpha = 0.72f), shape)
                .border(2.5.dp, BirdyColors.Gold.copy(alpha = 0.85f), shape)
                .padding(horizontal = 24.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OutlinedText(banner.zoneLabel, size = 15.sp, color = BirdyColors.Gold, thickness = 1.5.dp, down = 1.5.dp)
            OutlinedText(banner.name, size = 30.sp, thickness = 2.5.dp, down = 2.5.dp)
        }
    }
}

/** Tap ripple pool (4 reused ripples, 0.35s scale+fade, main-b.md §12). */
@Composable
fun TapFxOverlay(fx: List<TapFxUi>, sizeOf: androidx.compose.ui.unit.DpSize, modifier: Modifier = Modifier) {
    if (fx.isEmpty()) return
    Box(modifier.fillMaxSize()) {
        for (r in fx) {
            val progress = (r.age / 0.35f).coerceIn(0f, 1f)
            val scale = if (LocalReducedMotion.current) 1f else 0.5f + 0.75f * progress
            val fadeAlpha = 1f - progress
            Box(
                Modifier
                    .offset(sizeOf.width * r.x - 16.dp * scale, sizeOf.height * r.y - 16.dp * scale)
                    // Scaled as a layer: a growing font size would lay the text out anew every frame.
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = fadeAlpha
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
            ) {
                val glyph = when { r.dir < 0 -> "◀"; r.dir > 0 -> "▶"; else -> "▲" }
                OutlinedText(glyph, size = 20.sp, thickness = 1.dp / scale, down = 2.dp / scale)
            }
        }
    }
}
