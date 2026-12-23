package de.robinrehbein.birdy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.robinrehbein.birdy.game.DeathCause
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.Menu
import de.robinrehbein.birdy.game.RunSummary
import de.robinrehbein.birdy.game.ShopCategory
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.ShopTileUi
import de.robinrehbein.birdy.game.ShopUi
import de.robinrehbein.birdy.game.StartMenuUi
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.game.loop.MenuTexts
import de.robinrehbein.birdy.meta.Achievements
import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.meta.ContentTexts
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.LocalProgressRepository
import de.robinrehbein.birdy.meta.Mission
import de.robinrehbein.birdy.meta.Missions
import de.robinrehbein.birdy.meta.ProgressData
import de.robinrehbein.birdy.meta.RunResult
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.platform.FakeClock
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Renders the screens that show catalogue, mission and achievement texts with the real translated
 * strings, so long names can be checked by eye. PNGs go to `build/uitest/l10n/`.
 */
class LocalizedContentShotsTest {
    private val outDir = File("build/uitest/l10n").apply { mkdirs() }
    private val langs = listOf(Lang.FR, Lang.TR, Lang.ID, Lang.JA, Lang.ES, Lang.PT, Lang.IT, Lang.KO)

    private fun shoot(name: String, height: Int = 1280, state: (TableStrings, MenuTexts) -> UiState) {
        for (lang in langs) {
            val store = MemoryKeyValueStore()
            val strings = TableStrings(store, lang.code).also { it.setLang(lang) }
            val texts = MenuTexts(LocalProgressRepository(store, FakeClock(day = LocalDay(2026, 9, 28))), strings)
            val ui = state(strings, texts).copy(lang = lang)
            val image = ImageComposeScene(720, height, Density(2f)) {
                Box(Modifier.fillMaxSize().background(Color(0xFF4EC0CA))) { BirdyApp(ui, strings) {} }
            }.use { scene ->
                scene.render(0L)
                scene.render(16_000_000L)
                scene.render(2_000_000_000L)
            }
            val png = image.encodeToData(EncodedImageFormat.PNG) ?: error("encode failed")
            File(outDir, "$name-${lang.code}.png").writeBytes(png.bytes)
        }
    }

    private fun missions(texts: MenuTexts) =
        Missions.POOL.map { texts.mission(Mission(it.id, it.goals.last(), it.goals.last() / 2, 120, false)) }

    @Test
    fun missionsModal() = shoot("missions", height = 2000) { _, texts ->
        UiState(mode = GameMode.Ready, missionsOpen = true, start = StartMenuUi(missions = missions(texts)))
    }

    @Test
    fun achievements() = shoot("achievements", height = 4200) { _, texts ->
        UiState(mode = GameMode.Ready, menu = Menu.Achievements, achievements = texts.achievements())
    }

    @Test
    fun gameOver() = shoot("gameover") { _, texts ->
        val longest = Achievements.ALL.filter { it.id == "powers3" || it.id == "rareToadstool" }
        val summary = RunSummary(99, 15, 60.0, 3, DeathCause.PipeTop, RunResult(false, emptyList(), longest))
        UiState(mode = GameMode.Over, gameOverUi = texts.gameOver(summary))
    }

    private fun shopShot(name: String, category: ShopCategory, tab: ShopTab, selected: String) =
        shoot("shop-$name", height = 1600) { strings, _ ->
            val lang = strings.lang.value
            val upgrade = tab.kind == null
            val tiles = if (upgrade) {
                Catalog.upgrades.map {
                    ShopTileUi(it.id, ContentTexts.upgradeName(it, lang), false, it.id == selected, false, false, 0, icon = it.icon, level = 1, maxLevel = 5)
                }
            } else {
                Catalog.items(tab.kind!!).map { ShopTileUi(it.id, ContentTexts.itemName(it, lang), true, it.id == selected, false, false, it.price) }
            }
            val desc = when {
                upgrade -> ContentTexts.upgradeText(Catalog.upgrades.first { it.id == selected }, lang) +
                    " · " + strings.t("level", mapOf("n" to 1, "max" to 5))
                tab.kind == Kind.Skin ->
                    strings.t("rareOr", mapOf("text" to ContentTexts.achievementText(Achievements.ALL.first { it.skin == selected }, lang)))
                else -> ""
            }
            UiState(
                mode = GameMode.Ready,
                menu = Menu.Shop,
                progress = ProgressData(coins = 250),
                shop = ShopUi(
                    category = category, tab = tab, selectedId = selected, tiles = tiles,
                    name = tiles.first { it.id == selected }.name, desc = desc,
                    action = de.robinrehbein.birdy.game.ButtonUi(strings.t("buy", mapOf("n" to 6000))),
                    actionIsBuy = true, diceEnabled = true, surprise = null, rewardAd = null, stylePass = null,
                    adPrivacy = false, realBuy = null, realBuyProductId = null, billingBusy = false,
                ),
            )
        }

    @Test
    fun shopTabs() {
        shopShot("skins", ShopCategory.Bird, ShopTab.Skin, "toadstool")
        shopShot("patterns", ShopCategory.Bird, ShopTab.Pattern, "cheeks")
        shopShot("hats", ShopCategory.Bird, ShopTab.Hat, "viking")
        shopShot("eyes", ShopCategory.Bird, ShopTab.Eyes, "goggles")
        shopShot("beaks", ShopCategory.Bird, ShopTab.Beak, "hook")
        shopShot("trails", ShopCategory.Style, ShopTab.Trail, "leaves")
        shopShot("worlds", ShopCategory.Style, ShopTab.World, "mushroom")
        shopShot("pipes", ShopCategory.Style, ShopTab.Pipe, "blue")
        shopShot("upgrades", ShopCategory.Power, ShopTab.Upgrade, "magnet")
    }
}
