package de.robinrehbein.birdy.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.robinrehbein.birdy.game.ButtonUi
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.Menu
import de.robinrehbein.birdy.game.ShopCategory
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.ShopTileUi
import de.robinrehbein.birdy.game.ShopUi
import de.robinrehbein.birdy.game.StartMenuUi
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What TalkBack gets: names, roles and states in the game's language. */
class SemanticsTest {
    private class Spoken(val name: String, val role: Role?, val state: String?, val selected: Boolean?)

    @OptIn(ExperimentalComposeUiApi::class)
    private fun spoken(state: UiState, lang: Lang): List<Spoken> {
        val strings = TableStrings(MemoryKeyValueStore(), lang.code).also { it.setLang(lang) }
        return ImageComposeScene(1080, 2400, Density(2.625f)) { BirdyApp(state.copy(lang = lang), strings) {} }.use { scene ->
            scene.render(0L)
            scene.render(2_000_000_000L)
            val out = ArrayList<Spoken>()
            fun walk(n: SemanticsNode) {
                val c = n.config
                val name = c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
                    ?: c.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
                if (name != null) {
                    out += Spoken(
                        name,
                        c.getOrNull(SemanticsProperties.Role),
                        c.getOrNull(SemanticsProperties.StateDescription),
                        c.getOrNull(SemanticsProperties.Selected),
                    )
                }
                n.children.forEach(::walk)
            }
            scene.semanticsOwners.forEach { walk(it.rootSemanticsNode) }
            out
        }
    }

    private fun List<Spoken>.one(name: String) = singleOrNull { it.name == name }
        ?: error("no single '$name' in ${map { it.name }}")

    @Test
    fun cornerChipsAreNamedInEveryLanguage() {
        for (lang in Lang.entries) {
            val s = TableStrings(MemoryKeyValueStore(), lang.code).also { it.setLang(lang) }
            val nodes = spoken(UiState(mode = GameMode.Ready, muted = true), lang)
            val sound = nodes.one(s.t("a11ySound"))
            assertEquals(Role.Switch, sound.role)
            assertEquals(s.t("stateOff"), sound.state)
            assertEquals(Role.Button, nodes.one(s.t("settings")).role)
        }
    }

    @Test
    fun settingsTogglesAndLanguagesHaveRoleAndState() {
        val state = UiState(mode = GameMode.Ready, settingsOpen = true, reducedMotion = true, start = StartMenuUi(firstRuns = false))
        val nodes = spoken(state, Lang.FR)
        val motion = nodes.one("Réduire les animations")
        assertEquals(Role.Switch, motion.role)
        assertEquals("Activé", motion.state)
        val french = nodes.one(Lang.FR.nativeName)
        assertEquals(Role.RadioButton, french.role)
        assertEquals(true, french.selected)
        // Outline copies and the check mark are not read.
        assertTrue(nodes.none { "✓" in it.name }, nodes.map { it.name }.toString())
        assertTrue(nodes.none { it.name == "Paramètres, Paramètres" || it.name.startsWith("Retour, Retour") })
    }

    @Test
    fun pauseButtonIsNamed() {
        val nodes = spoken(UiState(mode = GameMode.Playing), Lang.ES)
        assertEquals(Role.Button, nodes.one("Pausa").role)
    }

    @Test
    fun shopTilesSayNameAndState() {
        val shop = ShopUi(
            category = ShopCategory.Bird,
            tab = ShopTab.Skin,
            selectedId = "sunny",
            tiles = listOf(
                ShopTileUi("sunny", "Sunny", locked = false, selected = true, equipped = true, rare = false, price = 0),
                ShopTileUi("gold", "Gold", locked = true, selected = false, equipped = false, rare = true, price = 1500),
            ),
            name = "Heading",
            desc = "",
            action = ButtonUi("Select"),
            actionIsBuy = false,
            diceEnabled = true,
            surprise = null,
            rewardAd = null,
            stylePass = null,
            adPrivacy = false,
            realBuy = null,
            realBuyProductId = null,
            billingBusy = false,
        )
        val nodes = spoken(UiState(mode = GameMode.Ready, menu = Menu.Shop, shop = shop), Lang.EN)
        val sunny = nodes.one("Sunny")
        assertEquals("Equipped", sunny.state)
        assertEquals(true, sunny.selected)
        assertEquals("Locked, 1500 coins, Rare", nodes.one("Gold").state)
    }
}
