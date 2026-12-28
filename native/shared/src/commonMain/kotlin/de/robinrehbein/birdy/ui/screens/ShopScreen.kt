package de.robinrehbein.birdy.ui.screens

import androidx.compose.ui.semantics.Role
import de.robinrehbein.birdy.game.ShopTileUi
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.TextAutoSize
import de.robinrehbein.birdy.ui.fadeBottom
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import de.robinrehbein.birdy.ui.MinTouchTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.robinrehbein.birdy.game.Menu
import de.robinrehbein.birdy.game.ShopCategory
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.ShopUi
import de.robinrehbein.birdy.game.ThumbnailUi
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.meta.SkinItem
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.meta.TrailItem
import de.robinrehbein.birdy.platform.RewardKind
import de.robinrehbein.birdy.platform.purchase.ProductIds
import de.robinrehbein.birdy.ui.BirdyColors
import de.robinrehbein.birdy.ui.ButtonStyle
import de.robinrehbein.birdy.ui.GameButton
import de.robinrehbein.birdy.ui.GameIcon
import de.robinrehbein.birdy.ui.Heading
import de.robinrehbein.birdy.ui.MenuLayout
import de.robinrehbein.birdy.ui.OutlinedText
import de.robinrehbein.birdy.ui.Panel
import de.robinrehbein.birdy.ui.RichText
import de.robinrehbein.birdy.ui.ShopTile
import de.robinrehbein.birdy.ui.TextLink
import de.robinrehbein.birdy.ui.bodyFont
import de.robinrehbein.birdy.ui.displayFont

/**
 * Consolidated 4-category Shop screen:
 * - **Bird** (`shopCatBird`): sub-pills for Skin, Pattern, Hat, Eyes, Beak + Randomize Dice
 * - **Style & Worlds** (`shopCatStyle`): sub-pills for Trail, World, Pipe
 * - **Power-Ups** (`shopCatPower`): 5-level upgrades including Coin Boost
 * - **Deals** (`shopCatDeals`): Starter Pack, Remove Ads, Daily Bonus Box, Rewarded Coins, Style Pass
 */
@Composable
fun ShopScreen(
    ui: ShopUi,
    strings: Strings,
    onCommand: (UiCommand) -> Unit,
    modifier: Modifier = Modifier,
    thumbnails: Map<String, ThumbnailUi> = emptyMap(),
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // 68 % leaves the bird its band; short screens may take more, but never cover the title.
        val panelMax = minOf(maxOf(maxHeight * 0.68f, 480.dp), maxHeight - 170.dp, 600.dp)
        val gridMax = minOf(maxHeight * 0.29f, 212.dp)
        val headingText = if (ui.category == ShopCategory.Deals) cleanLabel(strings.t(ShopCategory.Deals.titleKey)) else ui.name

        MenuLayout(
            menu = Menu.Shop,
            onCommand = onCommand,
            title = { Heading(headingText, size = 40.sp) },
        ) { frame ->
            // Only the grid (or the deals) shrinks and scrolls: tabs, actions and Back stay visible.
            Panel(frame.heightIn(max = panelMax), padH = 14.dp, padV = 16.dp) {
                ShopCategoriesBar(ui.category, strings, onCommand)

                if (ui.category == ShopCategory.Deals) {
                    val dealsScroll = rememberScrollState()
                    Column(Modifier.weight(1f, fill = false).fadeBottom(dealsScroll.canScrollForward).verticalScroll(dealsScroll)) {
                        DealsContent(ui, strings, onCommand)
                    }
                } else {
                    if (ui.category.tabs.size > 1 || ui.category == ShopCategory.Bird) {
                        SubTabsRow(ui.category, ui.tab, ui.diceEnabled, strings, onCommand)
                    }

                    val gridState = rememberLazyGridState()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        state = gridState,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .heightIn(max = gridMax)
                            .fadeBottom(gridState.canScrollForward),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(ui.tiles, key = { it.id }) { tile ->
                            val item = ui.tab.kind?.let { Catalog.find(it, tile.id) }
                            val flatColor = (item as? SkinItem)?.body
                            val trailColors = (item as? TrailItem)?.colors ?: emptyList()
                            val thumb = tile.thumbKey?.let { thumbnails[it] }
                            ShopTile(
                                tile = tile,
                                stateText = tileState(tile, strings),
                                tab = ui.tab,
                                flatColor = flatColor,
                                trailColors = trailColors,
                                thumbnail = thumb,
                                item = item,
                                onClick = {
                                    if (ui.tab == ShopTab.Upgrade) onCommand(UiCommand.ShopItem(Kind.Skin, tile.id))
                                    else ui.tab.kind?.let { onCommand(UiCommand.ShopItem(it, tile.id)) }
                                },
                            )
                        }
                    }

                    if (ui.desc.isNotEmpty()) {
                        RichText(ui.desc, Modifier.fillMaxWidth().padding(bottom = 10.dp), size = 13.sp, center = true)
                    }

                    if (ui.realBuy != null) {
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GameButton(
                                ui.action.label,
                                { onCommand(UiCommand.ShopAction) },
                                Modifier.weight(1.1f).fillMaxHeight(),
                                if (ui.actionIsBuy) ButtonStyle.Gold else ButtonStyle.Primary,
                                enabled = ui.action.enabled,
                            )
                            GameButton(
                                ui.realBuy.label,
                                { ui.realBuyProductId?.let { onCommand(UiCommand.BuyReal(it)) } },
                                Modifier.weight(1f).fillMaxHeight(),
                                ButtonStyle.RealMoney,
                                enabled = ui.realBuy.enabled && !ui.billingBusy,
                            )
                        }
                    } else {
                        GameButton(
                            ui.action.label,
                            { onCommand(UiCommand.ShopAction) },
                            Modifier.fillMaxWidth(),
                            if (ui.actionIsBuy) ButtonStyle.Gold else ButtonStyle.Primary,
                            enabled = ui.action.enabled,
                        )
                    }

                    if (ui.surprise != null && ui.tab != ShopTab.Upgrade) {
                        GameButton(
                            ui.surprise.label,
                            { onCommand(UiCommand.Surprise(ui.tab.kind ?: Kind.Skin)) },
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            ButtonStyle.Surprise,
                            enabled = ui.surprise.enabled,
                        )
                    }
                }

                GameButton(
                    strings.t("back"),
                    { onCommand(UiCommand.OpenShop(false)) },
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    ButtonStyle.Secondary,
                )
            }
        }
    }
}

/** What the tile's check, star, lock and pips show, in words. */
private fun tileState(tile: ShopTileUi, strings: Strings): String = listOfNotNull(
    if (tile.equipped) strings.t("a11yEquipped") else null,
    if (tile.locked) strings.t("a11yLocked", mapOf("n" to tile.price)) else null,
    if (tile.rare) strings.t("rare") else null,
    if (tile.maxLevel > 0) strings.t("level", mapOf("n" to tile.level, "max" to tile.maxLevel)) else null,
).joinToString(", ")

@Composable
private fun ShopCategoriesBar(active: ShopCategory, strings: Strings, onCommand: (UiCommand) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (cat in ShopCategory.entries) {
            val selected = cat == active
            val bg = when {
                selected && cat == ShopCategory.Deals -> BirdyColors.Gold
                selected -> BirdyColors.Orange
                else -> BirdyColors.PanelInset
            }
            CategoryButton(
                icon = cat.icon,
                label = cleanLabel(strings.t(cat.titleKey)),
                bg = bg,
                selected = selected,
                modifier = Modifier.weight(1f),
                onClick = { onCommand(UiCommand.SelectShopCategory(cat)) },
            )
        }
    }
}

@Composable
private fun CategoryButton(
    icon: String,
    label: String,
    bg: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick),
        propagateMinConstraints = true,
    ) {
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(BirdyColors.Ink, shape))
        Column(
            Modifier
                .background(bg, shape)
                .border(3.dp, BirdyColors.Ink, shape)
                .padding(top = 6.dp, bottom = 5.dp, start = 4.dp, end = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            GameIcon(icon, size = 20.dp)
            BasicText(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = if (selected) displayFont() else bodyFont(),
                    fontSize = 11.sp,
                    color = if (selected) BirdyColors.White else BirdyColors.Ink,
                ),
            )
        }
    }
}

@Composable
private fun SubTabsRow(
    category: ShopCategory,
    active: ShopTab,
    diceEnabled: Boolean,
    strings: Strings,
    onCommand: (UiCommand) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (tab in category.tabs) {
            val selected = tab == active
            SubPill(
                icon = tab.icon,
                label = strings.t("tab_${tab.id}"),
                bg = if (selected) BirdyColors.Orange else BirdyColors.PanelInset,
                selected = selected,
                enabled = true,
                modifier = Modifier.weight(1f),
                onClick = { onCommand(UiCommand.SelectShopTab(tab)) },
            )
        }
        if (category == ShopCategory.Bird) {
            SubPill(
                icon = "dice",
                label = strings.t("tab_dice"),
                bg = BirdyColors.Purple,
                selected = true,
                enabled = diceEnabled,
                modifier = Modifier.weight(1f),
                isTab = false,
                onClick = { onCommand(UiCommand.RandomizeOutfit) },
            )
        }
    }
}

@Composable
private fun SubPill(
    icon: String,
    label: String,
    bg: Color,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isTab: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .background(bg, shape)
            .border(2.dp, BirdyColors.Ink, shape)
            .then(
                // The dice is an action, not one of the tabs.
                if (isTab) Modifier.selectable(selected = selected, enabled = enabled, role = Role.Tab, onClick = onClick)
                else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            )
            .heightIn(min = MinTouchTarget)
            .padding(vertical = 5.dp, horizontal = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            GameIcon(icon, size = 16.dp)
            BasicText(
                label,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 10.sp, stepSize = 0.5.sp),
                style = TextStyle(
                    fontFamily = bodyFont(),
                    color = if (selected) BirdyColors.White else BirdyColors.Ink,
                ),
            )
        }
    }
}

@Composable
private fun DealsContent(ui: ShopUi, strings: Strings, onCommand: (UiCommand) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Starter Pack spotlight card
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    if (ui.starterPackOwned) BirdyColors.MissionDone else BirdyColors.Gold.copy(alpha = 0.22f),
                    RoundedCornerShape(14.dp),
                )
                .border(3.dp, BirdyColors.Ink, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GameIcon("star", size = 22.dp)
                OutlinedText(strings.t("starterPackTitle"), size = 19.sp, thickness = 1.5.dp, down = 2.dp, color = BirdyColors.Orange)
            }
            RichText(strings.t("starterPackDesc"), size = 13.sp, center = true)
            ui.starterPackBuy?.let { btn ->
                GameButton(
                    btn.label,
                    { onCommand(UiCommand.BuyReal(ProductIds.STARTER_PACK)) },
                    Modifier.fillMaxWidth(),
                    if (ui.starterPackOwned) ButtonStyle.Secondary else ButtonStyle.Gift,
                    enabled = btn.enabled && !ui.billingBusy,
                )
            }
        }

        ui.removeAdsBuy?.let { btn ->
            GameButton(
                btn.label,
                { onCommand(UiCommand.BuyReal(ProductIds.REMOVE_ADS)) },
                Modifier.fillMaxWidth(),
                ButtonStyle.RealMoney,
                enabled = btn.enabled && !ui.billingBusy,
            )
        }

        ui.dailyBoxAd?.let { btn ->
            GameButton(
                btn.label,
                { onCommand(UiCommand.RequestRewardedAd(RewardKind.DailyBox)) },
                Modifier.fillMaxWidth(),
                ButtonStyle.Gift,
                enabled = btn.enabled,
            )
        }

        ui.rewardAd?.let { btn ->
            GameButton(
                btn.label,
                { onCommand(UiCommand.RequestRewardedAd(RewardKind.Coins)) },
                Modifier.fillMaxWidth(),
                ButtonStyle.Purple,
                enabled = btn.enabled,
            )
        }

        ui.stylePass?.let { btn ->
            GameButton(
                btn.label,
                { onCommand(UiCommand.RequestRewardedAd(RewardKind.Pass)) },
                Modifier.fillMaxWidth(),
                ButtonStyle.Purple,
                enabled = btn.enabled,
            )
        }

        if (ui.adPrivacy) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.Center) {
                TextLink(strings.t("adPrivacy"), { onCommand(UiCommand.AdPrivacy) })
            }
        }
    }
}
