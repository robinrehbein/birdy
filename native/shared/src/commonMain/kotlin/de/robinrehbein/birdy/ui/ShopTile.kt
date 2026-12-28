package de.robinrehbein.birdy.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.ShopTileUi
import de.robinrehbein.birdy.game.ThumbnailUi
import de.robinrehbein.birdy.meta.CatalogItem
import de.robinrehbein.birdy.meta.PipeItem
import de.robinrehbein.birdy.meta.SkinItem
import de.robinrehbein.birdy.meta.WorldItem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Trail tiles: sky blue behind the colour dots (`tileBg`). */
private val TrailSky = Color(0xFF6FB8E6)
private val FlatDot = Color(0xFFFFF6D5)
private val ThumbBg = Color(0xFFBFE6F5)
private val PipOn = Color(0xFF7BE07B)

/** main.js `tileBg` trail dots: centre (x %, y %) of each dot, radius 11 % of the swatch. */
private val TRAIL_DOTS = listOf(25 to 30, 55 to 22, 75 to 50, 40 to 60, 62 to 78, 22 to 70)

/**
 * `tileBg()` (main-b.md §7.2): the flat/gradient background of a shop tile's dot behind its
 * icon/thumbnail. The trail dots themselves are drawn by [TrailSwatch]; [item] gives world and
 * pipe tiles their own colours.
 */
fun tileBrush(kind: ShopTab, flatColor: Int?, trailColors: List<Int>, item: CatalogItem? = null): Brush = when (kind) {
    ShopTab.Skin -> solid(flatColor?.toComposeColor() ?: BirdyColors.PanelInset)
    ShopTab.Trail -> solid(if (trailColors.isEmpty()) BirdyColors.PanelInset else trailBg(item?.id))
    ShopTab.World -> {
        val p = (item as? WorldItem)?.palette
        val top = p?.top?.toComposeColor() ?: Color(0xFF2A9BD0)
        val horizon = p?.horizon?.toComposeColor() ?: Color(0xFFA6E4EA)
        val grass = p?.grass?.toComposeColor() ?: Color(0xFF73BF2E)
        Brush.verticalGradient(0f to top, 0.55f to horizon, 0.56f to grass, 1f to grass)
    }
    ShopTab.Pipe -> {
        val c = (item as? PipeItem)?.colors
        val pipe = c?.pipe?.toComposeColor() ?: Color(0xFF73BF2E)
        val light = c?.light?.toComposeColor() ?: Color(0xFFB2EA6C)
        val dark = c?.dark?.toComposeColor() ?: Color(0xFF4F8A1F)
        Brush.horizontalGradient(
            0f to pipe, 0.2f to pipe, 0.2f to light, 0.36f to light, 0.36f to pipe,
            0.66f to pipe, 0.66f to dark, 0.8f to dark, 0.8f to pipe, 1f to pipe,
        )
    }
    else -> solid(FlatDot)
}

private fun trailBg(trailId: String?): Color = when (trailId) {
    "neon", "stardust" -> Color(0xFF231B45)
    "goldrain" -> Color(0xFF2A2348)
    "fire" -> Color(0xFF3B2438)
    "snow" -> Color(0xFF4A8AC2)
    "leaves" -> Color(0xFF7CC4E0)
    else -> TrailSky
}

private fun solid(c: Color): Brush = Brush.linearGradient(listOf(c, c))

/** One shop grid tile (`.skin` button, reused for every kind and for upgrades, main-b.md §7). */
@Composable
fun ShopTile(
    tile: ShopTileUi,
    tab: ShopTab,
    flatColor: Int?,
    trailColors: List<Int>,
    thumbnail: ThumbnailUi?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    item: CatalogItem? = null,
    stateText: String = "",
) {
    val shape = RoundedCornerShape(12.dp)
    // `.skin.sel { background: #fcb800; transform: translateY(-2px) }`.
    val bg = if (tile.selected) BirdyColors.Gold else BirdyColors.PanelInset
    Box(modifier.aspectRatio(1f).offset(y = if (tile.selected) (-2).dp else 0.dp).selectable(selected = tile.selected, role = Role.RadioButton, onClick = onClick)
        .semantics {
            contentDescription = tile.name
            if (stateText.isNotEmpty()) stateDescription = stateText
        }) {
        // `box-shadow: 0 3px 0 #543847`.
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(BirdyColors.Ink, shape))
        BoxWithConstraints(Modifier.matchParentSize().background(bg, shape).border(3.dp, BirdyColors.Ink, shape).clearAndSetSemantics {}) {
        val tileWidth = maxWidth
        Column(
            Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            val thumb = tile.thumbKey != null
            val rounded = thumb || tab == ShopTab.Pipe
            // `.skin .dot { width: 70% }`, `.dot.thumb { width: 86%; border-radius: 28% }`; shrink
            // slightly when locked so the price sits cleanly inside the bottom border.
            val dotShape: Shape = if (rounded) RoundedCornerShape(28) else CircleShape
            val maxFrac = when {
                tile.locked && rounded -> 0.76f
                tile.locked -> 0.60f
                thumb -> 0.86f
                else -> 0.7f
            }
            Box(
                Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = tileWidth * maxFrac)
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .alpha(if (tile.locked) 0.75f else 1f)
                    .clip(dotShape)
                    .background(if (thumb) solid(ThumbBg) else tileBrush(tab, flatColor, trailColors, item))
                    .border(2.dp, BirdyColors.Ink, dotShape),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    tab == ShopTab.Skin && item is SkinItem -> SkinSwatch(item)
                    tab == ShopTab.Trail && trailColors.isNotEmpty() -> TrailSwatch(tile.id, trailColors)
                    tab == ShopTab.Pipe && item is PipeItem -> PipeSwatch(item)
                }
                if (thumbnail != null) ThumbnailImage(thumbnail, Modifier.fillMaxSize())
                when {
                    tile.closeIcon -> GameIcon("close", modifier = Modifier.fillMaxSize(0.7f))
                    tile.icon != null -> GameIcon(tile.icon, modifier = Modifier.fillMaxSize(0.7f))
                }
            }
            if (tile.locked) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GameIcon("lock", size = 10.dp, style = IconStyle.Sticker)
                    InkText(tile.price.toString(), Modifier.padding(start = 1.5.dp), size = 11.sp)
                }
            }
            if (tile.maxLevel > 0) UpgradePips(tile.level, tile.maxLevel)
        }
        }
        if (tile.equipped) {
            GameIcon("check", size = 17.dp, modifier = Modifier.offset(3.dp, 3.dp))
        }
        if (tile.rare) {
            GameIcon("star", size = 13.dp, style = IconStyle.Sticker, modifier = Modifier.align(Alignment.TopEnd).offset((-2).dp, 2.dp))
        }
    }
}

/** `.skin.upgrade .pips`: 6dp dots 2.5px apart so 5 levels fit cleanly in a 5-column tile. */
@Composable
private fun UpgradePips(level: Int, max: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
        repeat(max) { i ->
            val pip = Modifier.size(6.dp)
            if (i < level) {
                Box(pip.background(BirdyColors.Ink, CircleShape).padding(1.dp).background(PipOn, CircleShape))
            } else {
                Box(pip.background(BirdyColors.Ink.copy(alpha = 0.25f), CircleShape))
            }
        }
    }
}

/** Bespoke skin swatch matching each skin's 3D palette, metallic finish, or animated FX motif. */
@Composable
private fun SkinSwatch(skin: SkinItem) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h / 2f)
        when (skin.fx) {
            "toadstool" -> {
                drawRect(Color(0xFFE0302A))
                drawCircle(Color(0xFFFFF3E0), radius = w * 0.56f, center = Offset(w * 0.5f, h * 1.24f))
                drawCircle(Color(0xFFFFFDF5), w * 0.11f, Offset(w * 0.28f, h * 0.34f))
                drawCircle(Color(0xFFFFFDF5), w * 0.085f, Offset(w * 0.70f, h * 0.28f))
                drawCircle(Color(0xFFFFFDF5), w * 0.125f, Offset(w * 0.66f, h * 0.60f))
                drawCircle(Color(0xFFFFFDF5), w * 0.07f, Offset(w * 0.33f, h * 0.64f))
                drawGloss(w, h)
            }
            "basketball" -> {
                drawRect(
                    Brush.radialGradient(
                        0f to Color(0xFFFFA860),
                        0.6f to Color(0xFFF26B1D),
                        1f to Color(0xFFC94D0E),
                        center = Offset(w * 0.35f, h * 0.30f),
                        radius = w * 0.85f,
                    ),
                )
                val seam = Color(0xFF3A2418)
                val sw = w * 0.065f
                drawLine(seam, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = sw)
                drawLine(seam, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = sw)
                drawCircle(seam, w * 0.42f, Offset(-w * 0.14f, h * 0.5f), style = Stroke(sw))
                drawCircle(seam, w * 0.42f, Offset(w * 1.14f, h * 0.5f), style = Stroke(sw))
            }
            "football" -> {
                drawRect(
                    Brush.radialGradient(
                        0f to Color(0xFFFFFFFF),
                        1f to Color(0xFFE2E4EA),
                        center = Offset(w * 0.35f, h * 0.30f),
                        radius = w * 0.8f,
                    ),
                )
                val pent = Color(0xFF222226)
                val seam = Color(0xFF55555E)
                for (i in 0 until 5) {
                    val a = i * (2.0 * PI / 5.0) - PI / 2.0
                    val px = w * 0.5f + cos(a).toFloat() * w * 0.48f
                    val py = h * 0.5f + sin(a).toFloat() * h * 0.48f
                    drawLine(seam, c, Offset(px, py), strokeWidth = w * 0.03f)
                    drawPolygon(Offset(px, py), w * 0.17f, 5, a, pent)
                }
                drawPolygon(c, w * 0.21f, 5, -PI / 2.0, pent)
            }
            "water" -> {
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF1566B8), Color(0xFF1E7FD6), Color(0xFF4AB8FF)),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                )
                val wave = Path().apply {
                    moveTo(0f, h * 0.52f)
                    cubicTo(w * 0.28f, h * 0.36f, w * 0.68f, h * 0.68f, w, h * 0.46f)
                    lineTo(w, h * 0.65f)
                    cubicTo(w * 0.68f, h * 0.86f, w * 0.28f, h * 0.54f, 0f, h * 0.70f)
                    close()
                }
                drawPath(wave, Color(0xFF8FD9FF).copy(alpha = 0.42f))
                drawBubble(Offset(w * 0.30f, h * 0.68f), w * 0.11f)
                drawBubble(Offset(w * 0.66f, h * 0.36f), w * 0.09f)
                drawBubble(Offset(w * 0.44f, h * 0.28f), w * 0.06f)
            }
            "lava" -> {
                drawRect(
                    Brush.radialGradient(
                        0f to Color(0xFF4A2B24),
                        1f to Color(0xFF261614),
                        center = c,
                        radius = w * 0.7f,
                    ),
                )
                val cracks = Path().apply {
                    moveTo(w * 0.12f, h * 0.82f); lineTo(w * 0.40f, h * 0.54f); lineTo(w * 0.34f, h * 0.26f); lineTo(w * 0.55f, h * 0.06f)
                    moveTo(w * 0.40f, h * 0.54f); lineTo(w * 0.70f, h * 0.58f); lineTo(w * 0.90f, h * 0.32f)
                    moveTo(w * 0.54f, h * 0.92f); lineTo(w * 0.68f, h * 0.58f)
                }
                drawPath(cracks, Color(0xFFFF6A10), style = Stroke(w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(cracks, Color(0xFFFFC13B), style = Stroke(w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(cracks, Color(0xFFFFF49C), style = Stroke(w * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "diamond" -> {
                val facets = listOf(
                    Color(0xFFE6FBFF), Color(0xFF8FD3FF), Color(0xFFB8A8FF),
                    Color(0xFF7FE0F0), Color(0xFFD6F7FF), Color(0xFFA8C6FF),
                )
                val n = facets.size
                for (i in 0 until n) {
                    val a0 = i * (2.0 * PI / n) - 0.3
                    val a1 = (i + 1) * (2.0 * PI / n) - 0.3
                    val p = Path().apply {
                        moveTo(c.x, c.y)
                        lineTo(c.x + cos(a0).toFloat() * w, c.y + sin(a0).toFloat() * h)
                        lineTo(c.x + cos(a1).toFloat() * w, c.y + sin(a1).toFloat() * h)
                        close()
                    }
                    drawPath(p, facets[i])
                    drawLine(Color.White.copy(alpha = 0.6f), c, Offset(c.x + cos(a0).toFloat() * w, c.y + sin(a0).toFloat() * h), strokeWidth = w * 0.025f)
                }
                drawPolygon(c, w * 0.24f, 6, -0.3, Color(0xFFF2FDFF).copy(alpha = 0.72f))
                drawFourPointStar(Offset(w * 0.68f, h * 0.30f), w * 0.14f, Color.White)
            }
            "galaxy" -> {
                drawRect(Brush.linearGradient(listOf(Color(0xFF150D38), Color(0xFF281862)), Offset.Zero, Offset(w, h)))
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFF9C69E8).copy(alpha = 0.65f), Color.Transparent), Offset(w * 0.32f, h * 0.72f), w * 0.48f),
                    radius = w * 0.48f,
                    center = Offset(w * 0.32f, h * 0.72f),
                )
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFF4AB8FF).copy(alpha = 0.55f), Color.Transparent), Offset(w * 0.74f, h * 0.34f), w * 0.44f),
                    radius = w * 0.44f,
                    center = Offset(w * 0.74f, h * 0.34f),
                )
                drawLine(
                    Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.9f)), Offset(w * 0.2f, h * 0.68f), Offset(w * 0.58f, h * 0.46f)),
                    Offset(w * 0.2f, h * 0.68f),
                    Offset(w * 0.58f, h * 0.46f),
                    strokeWidth = w * 0.035f,
                    cap = StrokeCap.Round,
                )
                drawFourPointStar(Offset(w * 0.28f, h * 0.30f), w * 0.11f, Color.White)
                drawFourPointStar(Offset(w * 0.70f, h * 0.64f), w * 0.09f, Color(0xFFFFF3B0))
                drawCircle(Color.White, w * 0.032f, Offset(w * 0.62f, h * 0.22f))
                drawCircle(Color.White, w * 0.028f, Offset(w * 0.38f, h * 0.78f))
            }
            else -> {
                if (skin.metal) {
                    drawRect(
                        Brush.linearGradient(
                            0f to Color(0xFFFFF6B0),
                            0.42f to Color(0xFFFFC629),
                            0.72f to Color(0xFFD48F00),
                            1f to Color(0xFFFFE57A),
                            start = Offset.Zero,
                            end = Offset(w, h),
                        ),
                    )
                    drawLine(Color.White.copy(alpha = 0.45f), Offset(0f, h * 0.62f), Offset(w * 0.62f, 0f), strokeWidth = w * 0.16f)
                    drawFourPointStar(Offset(w * 0.32f, h * 0.30f), w * 0.13f, Color.White)
                } else if (skin.id == "snowy") {
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color(0xFFF6F9FD),
                            0.62f to Color(0xFFE6EEF6),
                            1f to Color(0xFFD5E1EE),
                        ),
                    )
                    drawCircle(Color(0xFFD6E2EE), radius = w * 0.48f, center = Offset(w * 0.72f, h * 0.80f))
                    drawCircle(Color(0xFFB3C5D8), radius = w * 0.27f, center = Offset(w * 0.22f, h * 0.69f))
                    drawCircle(Color(0xFFC7D6E6), radius = w * 0.24f, center = Offset(w * 0.20f, h * 0.66f))
                    drawGloss(w, h)
                } else {
                    drawRect(skin.body.toComposeColor())
                    if (skin.belly != skin.body) {
                        drawCircle(skin.belly.toComposeColor(), radius = w * 0.45f, center = Offset(w * 0.72f, h * 0.78f))
                    }
                    if (skin.wing != skin.body && skin.wing != skin.belly && skin.wing != 0xfff6d5 && skin.wing != 0xdff1ff && skin.wing != 0xffe3dc && skin.wing != 0xe3fff0 && skin.wing != 0xffe5dc && skin.wing != 0xfff0f6) {
                        drawCircle(skin.wing.toComposeColor(), radius = w * 0.24f, center = Offset(w * 0.22f, h * 0.68f))
                    }
                    drawGloss(w, h)
                }
            }
        }
    }
}

/** Stylized trail preview inside the circular swatch using the trail's palette and theme. */
@Composable
private fun TrailSwatch(trailId: String, colors: List<Int>) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        fun col(i: Int) = colors[i % colors.size].toComposeColor()
        when (trailId) {
            "sparkle", "stardust" -> {
                val pts = listOf(0.28f to 0.32f to 0.14f, 0.66f to 0.26f to 0.11f, 0.44f to 0.62f to 0.15f, 0.74f to 0.68f to 0.10f)
                pts.forEachIndexed { i, (xy, r) ->
                    drawFourPointStar(Offset(w * xy.first, h * xy.second), w * r, col(i))
                }
                drawCircle(col(1), w * 0.045f, Offset(w * 0.24f, h * 0.72f))
                drawCircle(col(2), w * 0.04f, Offset(w * 0.56f, h * 0.42f))
            }
            "bubbles" -> {
                drawBubble(Offset(w * 0.32f, h * 0.64f), w * 0.18f, col(0))
                drawBubble(Offset(w * 0.64f, h * 0.36f), w * 0.15f, col(1))
                drawBubble(Offset(w * 0.44f, h * 0.26f), w * 0.10f, col(2))
                drawBubble(Offset(w * 0.70f, h * 0.72f), w * 0.11f, col(0))
            }
            "hearts" -> {
                drawMiniHeart(Offset(w * 0.32f, h * 0.36f), w * 0.15f, col(0))
                drawMiniHeart(Offset(w * 0.68f, h * 0.30f), w * 0.12f, col(1))
                drawMiniHeart(Offset(w * 0.48f, h * 0.66f), w * 0.17f, col(2))
                drawMiniHeart(Offset(w * 0.76f, h * 0.64f), w * 0.10f, col(0))
            }
            "confetti" -> {
                val specks = listOf(
                    Triple(0.28f, 0.30f, -25f), Triple(0.58f, 0.24f, 30f),
                    Triple(0.74f, 0.52f, -40f), Triple(0.42f, 0.56f, 20f),
                    Triple(0.24f, 0.68f, 45f), Triple(0.62f, 0.76f, -15f),
                )
                specks.forEachIndexed { i, (px, py, deg) ->
                    rotate(deg, pivot = Offset(w * px, h * py)) {
                        drawRoundRect(
                            col(i),
                            topLeft = Offset(w * px - w * 0.09f, h * py - w * 0.045f),
                            size = Size(w * 0.18f, w * 0.09f),
                            cornerRadius = CornerRadius(w * 0.025f),
                        )
                    }
                }
            }
            "snow" -> {
                drawSnowflake(Offset(w * 0.34f, h * 0.36f), w * 0.16f, col(0))
                drawSnowflake(Offset(w * 0.68f, h * 0.58f), w * 0.15f, col(1))
                drawCircle(col(2), w * 0.06f, Offset(w * 0.66f, h * 0.24f))
                drawCircle(col(0), w * 0.055f, Offset(w * 0.30f, h * 0.72f))
            }
            "leaves" -> {
                val leaves = listOf(
                    Triple(0.30f, 0.30f, -32f), Triple(0.68f, 0.28f, 28f),
                    Triple(0.45f, 0.62f, 42f), Triple(0.73f, 0.70f, -22f),
                )
                leaves.forEachIndexed { i, (px, py, deg) ->
                    val cx = w * px
                    val cy = h * py
                    val lw = w * 0.145f
                    val lh = w * 0.085f
                    rotate(deg, pivot = Offset(cx, cy)) {
                        val leaf = Path().apply {
                            moveTo(cx - lw, cy)
                            quadraticTo(cx, cy - lh * 1.65f, cx + lw, cy)
                            quadraticTo(cx, cy + lh * 1.65f, cx - lw, cy)
                            close()
                        }
                        drawPath(leaf, col(i))
                        drawLine(
                            Color(0xFF6B3418).copy(alpha = 0.55f),
                            Offset(cx - lw * 0.85f, cy),
                            Offset(cx + lw * 0.65f, cy),
                            strokeWidth = w * 0.022f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
            "neon" -> {
                for (i in 0 until 3) {
                    val y = h * (0.30f + i * 0.20f)
                    drawLine(col(i).copy(alpha = 0.4f), Offset(w * 0.14f, y + h * 0.10f), Offset(w * 0.86f, y - h * 0.10f), w * 0.11f, StrokeCap.Round)
                    drawLine(col(i), Offset(w * 0.16f, y + h * 0.09f), Offset(w * 0.84f, y - h * 0.09f), w * 0.05f, StrokeCap.Round)
                }
            }
            "rainbow" -> {
                val bandW = w * 0.065f
                colors.forEachIndexed { i, hex ->
                    val r = w * 0.44f - i * bandW * 0.85f
                    if (r > w * 0.08f) {
                        drawArc(
                            hex.toComposeColor(),
                            startAngle = 195f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(w * 0.5f - r, h * 0.66f - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(bandW, cap = StrokeCap.Round),
                        )
                    }
                }
            }
            "fire" -> {
                drawFlame(Offset(w * 0.5f, h * 0.54f), w * 0.28f, col(2))
                drawFlame(Offset(w * 0.5f, h * 0.58f), w * 0.20f, col(0))
                drawFlame(Offset(w * 0.5f, h * 0.62f), w * 0.12f, col(1))
                drawCircle(col(1), w * 0.045f, Offset(w * 0.28f, h * 0.34f))
                drawCircle(col(0), w * 0.04f, Offset(w * 0.72f, h * 0.30f))
            }
            "goldrain" -> {
                // Falling shimmer streaks behind gold drops & sparkling stars on twilight navy.
                val streaks = listOf(0.26f to 0.22f, 0.52f to 0.16f, 0.74f to 0.34f, 0.38f to 0.46f, 0.66f to 0.58f, 0.24f to 0.58f)
                streaks.forEachIndexed { i, (px, py) ->
                    drawLine(
                        col(i).copy(alpha = 0.55f),
                        Offset(w * px, h * py),
                        Offset(w * px, h * (py + 0.18f)),
                        strokeWidth = w * 0.036f,
                        cap = StrokeCap.Round,
                    )
                }
                val drops = listOf(0.26f to 0.42f, 0.52f to 0.36f, 0.74f to 0.56f, 0.38f to 0.68f, 0.66f to 0.78f, 0.24f to 0.78f)
                drops.forEachIndexed { i, (px, py) ->
                    val center = Offset(w * px, h * py)
                    drawCircle(col(i), w * 0.055f, center)
                }
                drawFourPointStar(Offset(w * 0.30f, h * 0.28f), w * 0.13f, Color(0xFFFFF6C4))
                drawFourPointStar(Offset(w * 0.70f, h * 0.30f), w * 0.11f, Color(0xFFFFD400))
                drawFourPointStar(Offset(w * 0.50f, h * 0.60f), w * 0.12f, Color.White)
            }
            else -> {
                val r = w * 0.11f
                TRAIL_DOTS.forEachIndexed { i, (x, y) ->
                    drawCircle(col(i), r, Offset(w * x / 100f, h * y / 100f))
                }
            }
        }
    }
}

/** 2.5D pipe silhouette swatch matching Birdy's striped pipes with lip collar and dark rim. */
@Composable
private fun PipeSwatch(pipe: PipeItem) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c = pipe.colors
        val base = c.pipe.toComposeColor()
        val light = c.light.toComposeColor()
        val dark = c.dark.toComposeColor()
        val ink = BirdyColors.Ink
        val stroke = w * 0.055f

        drawRect(ThumbBg)

        // Pipe shaft
        val sx = w * 0.27f
        val sw = w * 0.46f
        val sy = h * 0.47f
        drawRect(base, Offset(sx, sy), Size(sw, h - sy))
        drawRect(light, Offset(sx + sw * 0.16f, sy), Size(sw * 0.16f, h - sy))
        drawRect(dark, Offset(sx + sw * 0.70f, sy), Size(sw * 0.16f, h - sy))
        drawRect(ink, Offset(sx, sy), Size(sw, h - sy), style = Stroke(stroke))

        // Pipe lip collar (inset cleanly inside the rounded swatch)
        val lx = w * 0.17f
        val lw = w * 0.66f
        val ly = h * 0.24f
        val lh = h * 0.23f
        val cr = CornerRadius(w * 0.06f)
        drawRoundRect(base, Offset(lx, ly), Size(lw, lh), cr)
        drawRect(light, Offset(lx + lw * 0.14f, ly + stroke * 0.3f), Size(lw * 0.15f, lh - stroke * 0.6f))
        drawRect(dark, Offset(lx + lw * 0.72f, ly + stroke * 0.3f), Size(lw * 0.14f, lh - stroke * 0.6f))
        drawRect(dark, Offset(lx, ly + lh * 0.72f), Size(lw, lh * 0.28f))
        drawRoundRect(ink, Offset(lx, ly), Size(lw, lh), cr, style = Stroke(stroke))

        if (c.metal) {
            drawLine(Color.White.copy(alpha = 0.42f), Offset(0f, h * 0.58f), Offset(w * 0.58f, 0f), strokeWidth = w * 0.12f)
        }
    }
}

private fun DrawScope.drawGloss(w: Float, h: Float) {
    rotate(-35f, pivot = Offset(w * 0.30f, h * 0.24f)) {
        drawOval(Color.White.copy(alpha = 0.30f), Offset(w * 0.18f, h * 0.16f), Size(w * 0.24f, h * 0.14f))
    }
}

private fun DrawScope.drawFourPointStar(center: Offset, r: Float, color: Color) {
    val inner = r * 0.32f
    val path = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + r, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + r)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - r, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawPolygon(center: Offset, r: Float, sides: Int, startAngle: Double, color: Color) {
    val path = Path()
    for (i in 0 until sides) {
        val a = startAngle + i * (2.0 * PI / sides)
        val x = center.x + cos(a).toFloat() * r
        val y = center.y + sin(a).toFloat() * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawBubble(center: Offset, r: Float, tint: Color = Color(0xFFE8F7FF)) {
    drawCircle(tint.copy(alpha = 0.35f), r, center)
    drawCircle(Color(0xFFF2FAFF), r, center, style = Stroke(r * 0.22f))
    drawCircle(Color.White.copy(alpha = 0.85f), r * 0.26f, Offset(center.x - r * 0.32f, center.y - r * 0.32f))
}

private fun DrawScope.drawMiniHeart(center: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y + r * 0.85f)
        cubicTo(center.x - r * 1.3f, center.y + r * 0.1f, center.x - r * 0.85f, center.y - r * 0.9f, center.x, center.y - r * 0.28f)
        cubicTo(center.x + r * 0.85f, center.y - r * 0.9f, center.x + r * 1.3f, center.y + r * 0.1f, center.x, center.y + r * 0.85f)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawSnowflake(center: Offset, r: Float, color: Color) {
    val sw = r * 0.24f
    for (i in 0 until 3) {
        val a = i * (PI / 3.0)
        val dx = cos(a).toFloat() * r
        val dy = sin(a).toFloat() * r
        drawLine(color, Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), sw, StrokeCap.Round)
    }
}

private fun DrawScope.drawFlame(center: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - r * 1.3f)
        cubicTo(center.x + r * 0.9f, center.y - r * 0.2f, center.x + r, center.y + r * 0.8f, center.x, center.y + r)
        cubicTo(center.x - r, center.y + r * 0.8f, center.x - r * 0.9f, center.y - r * 0.2f, center.x, center.y - r * 1.3f)
        close()
    }
    drawPath(path, color)
}

/**
 * Cached 3D thumbnail (main-b.md §7.1). Built from [ThumbnailUi.argb] with only common-Compose
 * APIs (per-pixel `Canvas.drawRect`, cached by [remember]).
 */
@Composable
fun ThumbnailImage(thumb: ThumbnailUi, modifier: Modifier = Modifier) {
    val bitmap = remember(thumb) { argbToImageBitmap(thumb.size, thumb.argb) }
    androidx.compose.foundation.Image(BitmapPainter(bitmap), contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
}

private fun argbToImageBitmap(size: Int, argb: IntArray): ImageBitmap {
    val bmp = ImageBitmap(size, size)
    val canvas = androidx.compose.ui.graphics.Canvas(bmp)
    val paint = androidx.compose.ui.graphics.Paint()
    for (y in 0 until size) {
        for (x in 0 until size) {
            paint.color = Color(argb[y * size + x])
            canvas.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, paint)
        }
    }
    return bmp
}
