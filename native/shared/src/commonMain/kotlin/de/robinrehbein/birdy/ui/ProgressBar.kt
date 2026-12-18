package de.robinrehbein.birdy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Mission/achievement/next-unlock progress bar (`.bar > i`, style.css:389-390, 613-614). */
@Composable
fun ProgressBar(
    percent: Int,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    fill: Color = BirdyColors.Green,
    track: Color = BirdyColors.Ink.copy(alpha = 0.25f),
) {
    val shape = RoundedCornerShape(height / 2)
    Box(modifier.fillMaxWidth().height(height).background(track, shape)) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(percent.coerceIn(0, 100) / 100f)
                .align(Alignment.CenterStart)
                .clip(shape)
                .background(fill, shape)
                .drawBehind {
                    drawRect(
                        Color.White.copy(alpha = 0.28f),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height * 0.38f),
                    )
                },
        )
    }
}
