package de.robinrehbein.birdy.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Coin count chip (`.wallet`): high-contrast plum pill with gold coin and spring coin-pop
 * feedback whenever [bumpKey] increments.
 */
@Composable
fun CoinChip(coins: Int, bumpKey: Int, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }
    val flash = remember { Animatable(0f) }
    val reducedMotion = LocalReducedMotion.current
    LaunchedEffect(bumpKey) {
        if (bumpKey != 0 && !reducedMotion) {
            launch {
                scale.snapTo(1.36f)
                scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
            }
            launch {
                flash.snapTo(1f)
                flash.animateTo(0f, tween(420))
            }
        }
    }
    val displayedCoins by animateIntAsState(coins, tween(340), label = "walletCoins")
    val borderColor = lerp(BirdyColors.Ink, BirdyColors.Gold, flash.value)
    val bgColor = lerp(BirdyColors.Ink.copy(alpha = 0.72f), BirdyColors.Gold.copy(alpha = 0.85f), flash.value * 0.45f)
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .background(bgColor, shape)
            .border(2.5.dp, borderColor, shape)
            .padding(start = 7.dp, top = 4.dp, end = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CoinIcon(24.dp)
        OutlinedText(displayedCoins.toString(), size = 23.sp, thickness = 0.dp, down = 2.dp, color = BirdyColors.White)
    }
}
