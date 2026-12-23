package de.robinrehbein.birdy.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Crisp high-contrast arcade card: 4px ink border, 18px radius, 6dp ink drop shadow,
 * subtle top specular highlight and bottom bevel inset.
 * Set [scrollable] to scroll content inside the card frame without clipping the border or shadow.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    bg: Color = BirdyColors.Panel,
    inset: Color = BirdyColors.PanelInset,
    maxWidth: Dp = 360.dp,
    padH: Dp = 20.dp,
    padV: Dp = 20.dp,
    scrollable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .widthIn(max = maxWidth)
            .padding(bottom = 6.dp)
            .drawBehind {
                val r = CornerRadius(18.dp.toPx())
                val lip = 6.dp.toPx()
                val topGlow = 3.dp.toPx()
                drawRoundRect(BirdyColors.Ink, topLeft = Offset(0f, lip), size = size, cornerRadius = r)
                drawRoundRect(bg, size = size, cornerRadius = r)
                val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r)) }
                clipPath(clip) {
                    drawRect(BirdyColors.PanelHighlight.copy(alpha = 0.7f), topLeft = Offset.Zero, size = Size(size.width, topGlow + 4.dp.toPx()))
                    drawRect(inset, topLeft = Offset(0f, size.height - lip), size = Size(size.width, lip))
                }
            }
            .border(4.dp, BirdyColors.Ink, shape)
            .clip(shape)
            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = padH, vertical = padV),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/**
 * Outer padding of centred cards: the top keeps them clear of the corner chips and the wallet
 * (20dp + 44dp) on short screens.
 */
internal val ModalPadding = PaddingValues(start = 16.dp, top = 66.dp, end = 16.dp, bottom = 10.dp)

/** Dim scrim behind pause/game-over (`rgba(43,30,46,0.3)`; the backdrop blur is not reproduced). */
@Composable
fun Scrim(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(modifier.background(BirdyColors.Scrim))
}

/** `h2` (and `.menu-title h1`): Lilita 48px, `0 4px / 3px` ink outline, orange by default. */
@Composable
fun Heading(
    text: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit(48f, androidx.compose.ui.unit.TextUnitType.Sp),
    color: androidx.compose.ui.graphics.Color = BirdyColors.Orange,
) {
    OutlinedText(text, modifier, size = size, color = color, thickness = 3.dp, down = 4.dp)
}

/** Subtle bottom fade while scrolling content has more below, without washing out visible prices. */
internal fun Modifier.fadeBottom(on: Boolean): Modifier = if (!on) this else this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(0.86f to Color.Black, 1f to Color.Black.copy(alpha = 0.18f)),
            blendMode = BlendMode.DstIn,
        )
    }
