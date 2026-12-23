package de.robinrehbein.birdy.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Button presets: tactile arcade 3D buttons with spring press bounce.
 */
enum class ButtonStyle(
    val bg: Color,
    val textSp: Int,
    val padV: Int,
    val padH: Int,
    val lip: Int = 5,
    val disabledAlpha: Float = 0.55f,
    val disabledBg: Color? = null,
) {
    Primary(BirdyColors.Orange, 25, 11, 24, disabledAlpha = 0.78f, disabledBg = Color(0xFFCFC8B8)),
    Secondary(BirdyColors.Green, 19, 8, 18),
    Gift(BirdyColors.Gold, 19, 9, 16),
    Gold(BirdyColors.Gold, 25, 11, 24, disabledAlpha = 0.78f, disabledBg = Color(0xFFCFC8B8)),
    Surprise(BirdyColors.Purple, 16, 6, 10, lip = 3),
    Purple(BirdyColors.Purple, 15, 8, 10, disabledAlpha = 0.65f),
    RealMoney(BirdyColors.RealMoney, 15, 8, 10),
    Blue(BirdyColors.RealMoney, 16, 8, 12),
    Muted(Color(0xFF938A9B), 16, 7, 16, lip = 3, disabledAlpha = 0.45f),
    CoinPack(BirdyColors.Green, 12, 6, 4),
}

/** Smallest height of anything meant to be tapped. */
internal val MinTouchTarget = 44.dp

/**
 * Layout probe for UI tests: when provided, every [GameButton] reports its label and coordinates.
 * `null` (the default) adds nothing to the button.
 */
internal val LocalButtonProbe = staticCompositionLocalOf<((String, LayoutCoordinates) -> Unit)?> { null }

/**
 * Tactile 3D lip button with spring scale-bounce on tap and subtle top gloss highlight.
 */
@Composable
fun GameButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Primary,
    enabled: Boolean = true,
    richIcon: IconStyle = IconStyle.Badge,
    /** Spoken instead of the label when the label is only symbols. */
    description: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lip = style.lip.dp
    val pressOffset by animateDpAsState(if (pressed && enabled) lip - 1.dp else 0.dp, tween(70), label = "press")
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && !LocalReducedMotion.current) 0.955f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )
    val bg = if (enabled) style.bg else style.disabledBg ?: style.bg
    val shape = RoundedCornerShape(14.dp)
    val probe = LocalButtonProbe.current
    Box(
        modifier
            .then(if (probe != null) Modifier.onGloballyPositioned { probe(label, it) } else Modifier)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .heightIn(min = MinTouchTarget)
            .alpha(if (enabled) 1f else style.disabledAlpha)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        propagateMinConstraints = true,
    ) {
        Box(Modifier.matchParentSize().offset(y = lip).background(BirdyColors.Ink, shape))
        Box(
            Modifier
                .offset(y = pressOffset)
                .clip(shape)
                .background(bg, shape)
                .drawBehind {
                    drawRect(
                        Color.White.copy(alpha = if (enabled) 0.22f else 0.08f),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height * 0.28f),
                    )
                }
                .border(4.dp, BirdyColors.Ink, shape)
                .padding(horizontal = style.padH.dp, vertical = style.padV.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (description != null) Box(Modifier.clearAndSetSemantics {}) {
                RichText(label, size = style.textSp.sp, color = BirdyColors.White, font = displayFont(), iconStyle = richIcon, center = true)
            } else RichText(
                label,
                size = style.textSp.sp,
                color = BirdyColors.White,
                outline = BirdyColors.Ink,
                outlineWidth = 0.dp,
                shadowDown = 2.dp,
                font = displayFont(),
                iconStyle = richIcon,
                center = true,
            )
        }
    }
}

/** `.privacy-link`: 12px Fredoka, 75 % opacity, underlined, no button chrome. */
@Composable
fun TextLink(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = BirdyColors.Ink, size: Float = 12f) {
    androidx.compose.foundation.text.BasicText(
        label,
        modifier.clickable(role = Role.Button, onClick = onClick),
        style = androidx.compose.ui.text.TextStyle(
            fontFamily = bodyFont(),
            fontSize = androidx.compose.ui.unit.TextUnit(size, androidx.compose.ui.unit.TextUnitType.Sp),
            color = color.copy(alpha = color.alpha * 0.75f),
            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        ),
    )
}
