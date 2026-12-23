package de.robinrehbein.birdy.ui

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Text with the CSS 4-direction hard outline used everywhere in the JS UI
 * (`text-shadow: 0 D 0 ink, N 0 0 ink, -N 0 0 ink, 0 -N 0 ink`, D = [down], N = [thickness]).
 */
@Composable
fun OutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 26.sp,
    color: Color = BirdyColors.White,
    outline: Color = BirdyColors.Ink,
    thickness: Dp = 3.dp,
    font: FontFamily = displayFont(),
    down: Dp = thickness + 1.dp,
    align: TextAlign? = null,
) = OutlinedText(AnnotatedString(text), modifier, size, color, outline, thickness, font, down, align)

/** [OutlinedText] for multi-colour text (span colours apply to the fill only, e.g. "Bir" + "dy"). */
@Composable
fun OutlinedText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    size: TextUnit = 26.sp,
    color: Color = BirdyColors.White,
    outline: Color = BirdyColors.Ink,
    thickness: Dp = 3.dp,
    font: FontFamily = displayFont(),
    down: Dp = thickness + 1.dp,
    align: TextAlign? = null,
) {
    val base = TextStyle(fontFamily = font, fontSize = size, textAlign = align ?: TextAlign.Unspecified)
    val plain = AnnotatedString(text.text)
    val outlineStyle = base.copy(color = outline)
    Box(modifier) {
        if (down != 0.dp) {
            BasicText(plain, Modifier.clearAndSetSemantics {}.offset(0.dp, down), style = outlineStyle)
        }
        if (thickness > 0.dp) {
            BasicText(plain, Modifier.clearAndSetSemantics {}.offset(thickness, 0.dp), style = outlineStyle)
            BasicText(plain, Modifier.clearAndSetSemantics {}.offset(-thickness, 0.dp), style = outlineStyle)
            BasicText(plain, Modifier.clearAndSetSemantics {}.offset(0.dp, -thickness), style = outlineStyle)
        }
        BasicText(text, style = base.copy(color = color))
    }
}

/** Solid ink display text for light surfaces; the outline style is for the 3D scene and saturated buttons. */
@Composable
fun InkText(text: String, modifier: Modifier = Modifier, size: TextUnit = 16.sp, color: Color = BirdyColors.Ink) {
    BasicText(text, modifier, style = TextStyle(fontFamily = displayFont(), fontSize = size, color = color))
}

/** `text-shadow: 0 N 0 ink` only: the drop shadow buttons and chips use (no side strokes). */
@Composable
fun ShadowText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 26.sp,
    color: Color = BirdyColors.White,
    shadow: Color = BirdyColors.Ink,
    down: Dp = 2.dp,
    font: FontFamily = displayFont(),
) {
    val base = TextStyle(fontFamily = font, fontSize = size)
    Box(modifier) {
        BasicText(text, Modifier.clearAndSetSemantics {}.offset(0.dp, down), style = base.copy(color = shadow))
        BasicText(text, style = base.copy(color = color))
    }
}
