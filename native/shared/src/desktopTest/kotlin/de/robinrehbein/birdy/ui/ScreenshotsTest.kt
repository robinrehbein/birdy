package de.robinrehbein.birdy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.robinrehbein.birdy.game.AchievementUi
import de.robinrehbein.birdy.game.AchievementsUi
import de.robinrehbein.birdy.game.ButtonUi
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GameOverUi
import de.robinrehbein.birdy.game.Menu
import de.robinrehbein.birdy.game.MissionUi
import de.robinrehbein.birdy.game.NextUnlockUi
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.ReviveUi
import de.robinrehbein.birdy.game.ShopCategory
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.ShopTileUi
import de.robinrehbein.birdy.game.ShopUi
import de.robinrehbein.birdy.game.StartMenuUi
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.LeagueEntry
import de.robinrehbein.birdy.meta.LeagueStanding
import de.robinrehbein.birdy.meta.LeagueTier
import de.robinrehbein.birdy.meta.PendingLeagueReward
import de.robinrehbein.birdy.meta.ProgressData
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Renders every screen this task owns headless (Skia raster) at phone resolution, for DE and EN,
 * so they can be eyeballed with the Read tool (main-b UI acceptance criteria). Writes PNGs to
 * `native/build/uitest/` as PNGs; does not assert pixels (that's the JS-diff step, done by hand).
 */
class ScreenshotsTest {
    private val width = 1080
    private val height = 2400
    private val density = 2.625f
    private val outDir = File("build/uitest").apply { mkdirs() }

    private fun strings(lang: Lang): TableStrings {
        val store = MemoryKeyValueStore()
        val s = TableStrings(store, if (lang == Lang.DE) "de" else "en")
        s.setLang(lang)
        return s
    }

    private fun shoot(name: String, state: UiState) {
        check(skiaAvailable()) { "Skia/skiko runtime missing from desktopTest" }
        for (lang in Lang.entries) {
            val s = strings(lang)
            val image = ImageComposeScene(width, height, Density(density)) {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF4EC0CA))) {
                    BirdyApp(state.copy(lang = lang), s) {}
                }
            }.use { scene ->
                scene.render(0L)
                scene.render(16_000_000L)
            }
            val png = image.encodeToData(EncodedImageFormat.PNG) ?: error("encode failed")
            File(outDir, "$name-${lang.code}.png").writeBytes(png.bytes)
        }
    }

    @Test
    fun startMenuFirstRun() = shoot(
        "start-firstrun",
        UiState(mode = GameMode.Ready, menu = Menu.Start, start = StartMenuUi(best = 0, firstRuns = true)),
    )

    @Test
    fun startMenuWithMissionsAndGift() = shoot(
        "start-missions-gift",
        UiState(
            mode = GameMode.Ready,
            menu = Menu.Start,
            progress = ProgressData(coins = 420),
            league = LeagueStanding(
                weekKey = "2026-W40",
                tier = LeagueTier.Gold,
                entries = listOf(LeagueEntry("p", "Du", 87, true)),
                playerRank = 2,
                playerScore = 87,
                daysLeft = 3,
                pendingReward = PendingLeagueReward("2026-W39", 1, LeagueTier.Silver, LeagueTier.Gold, 200),
            ),
            start = StartMenuUi(
                best = 87,
                firstRuns = false,
                missions = listOf(
                    MissionUi("m1", "Sammle 20 Muenzen", 10, progress = 14, goal = 20, done = false),
                    MissionUi("m2", "Erreiche Zone 3", 15, progress = 3, goal = 3, done = true),
                ),
                giftLabel = "[gift] Tagesgeschenk · +40",
                dailyBoxAd = ButtonUi("[gift] Bonus-Kiste · Werbung"),
                startBoostAd = ButtonUi("[bolt] Start-Boost · Werbung"),
            ),
        ),
    )

    @Test
    fun hudPlaying() = shoot(
        "hud-playing",
        UiState(
            mode = GameMode.Playing,
            score = 46,
            runCoins = 12,
            lane = 2,
            zone = 1,
            zoneProgress = 0.6f,
            comboMultiplier = 3,
            feverActive = true,
            powerActive = listOf(true, false, false),
            power = listOf(0.6f, 0f, 0f),
            progress = ProgressData(coins = 420),
        ),
    )

    @Test
    fun reviveOffer() = shoot(
        "revive",
        UiState(
            mode = GameMode.Dead,
            score = 31,
            runCoins = 8,
            revive = ReviveUi(
                title = "Weiterfliegen?",
                percent = 72,
                accept = ButtonUi("Werbung ansehen"),
                coins = false,
                decline = "Nein danke",
                declineLocked = false,
            ),
        ),
    )

    @Test
    fun pauseScreen() = shoot(
        "pause",
        UiState(mode = GameMode.Playing, paused = true, score = 128, runCoins = 12, zone = 2),
    )

    @Test
    fun gameOverScreen() = shoot(
        "gameover",
        UiState(
            mode = GameMode.Over,
            progress = ProgressData(coins = 300),
            gameOverUi = GameOverUi(
                score = 99,
                coins = 15,
                best = 120,
                newBest = false,
                toBest = "Nur noch 22 bis zum Rekord!",
                achievementLines = listOf("[trophy] Erfolg: Frühstarter" to 20),
                missions = listOf(MissionUi("m1", "Sammle 20 Muenzen", 10, progress = 20, goal = 20, done = true)),
                zoneReached = "Zone 2 erreicht: Wiese",
                nextUnlock = NextUnlockUi(Kind.Skin, "sky", "Noch 50 [coin] bis Farbe „Himmel“", percent = 60, ready = false),
                doubleCoins = ButtonUi("+15 Münzen (Werbung)"),
                startBoostAd = ButtonUi("[bolt] Start-Boost · Werbung"),
            ),
        ),
    )

    @Test
    fun shopSkinsTab() = shoot(
        "shop-skins",
        UiState(
            mode = GameMode.Ready,
            menu = Menu.Shop,
            progress = ProgressData(coins = 250),
            shop = ShopUi(
                tab = ShopTab.Skin,
                selectedId = "sunny",
                tiles = Catalog.skins.mapIndexed { i, s ->
                    ShopTileUi(
                        s.id, s.name.de,
                        locked = i > 2,
                        selected = i == 0,
                        equipped = i == 0,
                        rare = s.rare,
                        price = s.price,
                    )
                },
                name = "Sunny",
                desc = "",
                action = ButtonUi("Ausgewählt", enabled = false),
                actionIsBuy = false,
                diceEnabled = true,
                surprise = ButtonUi("[gift] Überraschung · 150"),
                rewardAd = ButtonUi("▶ Anzeige ansehen · +30 Münzen (2/3 heute)"),
                stylePass = null,
                adPrivacy = false,
                realBuy = null,
                realBuyProductId = null,
                billingBusy = false,
            ),
        ),
    )

    @Test
    fun shopTrailsAndPipesSwatches() {
        shoot(
            "shop-trails",
            UiState(
                mode = GameMode.Ready,
                menu = Menu.Shop,
                progress = ProgressData(coins = 2500),
                shop = ShopUi(
                    category = ShopCategory.Style,
                    tab = ShopTab.Trail,
                    selectedId = "rainbow",
                    tiles = Catalog.trails.mapIndexed { i, tr ->
                        ShopTileUi(
                            tr.id, tr.name.de,
                            locked = i > 3,
                            selected = tr.id == "rainbow",
                            equipped = i == 0,
                            rare = false,
                            price = tr.price,
                            closeIcon = tr.colors.isEmpty(),
                        )
                    },
                    name = "Regenbogen",
                    desc = "",
                    action = ButtonUi("Kaufen · 1200", enabled = true),
                    actionIsBuy = true,
                    diceEnabled = true,
                    surprise = null,
                    rewardAd = null,
                    stylePass = null,
                    adPrivacy = false,
                    realBuy = null,
                    realBuyProductId = null,
                    billingBusy = false,
                ),
            ),
        )
        shoot(
            "shop-pipes",
            UiState(
                mode = GameMode.Ready,
                menu = Menu.Shop,
                progress = ProgressData(coins = 2500),
                shop = ShopUi(
                    category = ShopCategory.Style,
                    tab = ShopTab.Pipe,
                    selectedId = "gold",
                    tiles = Catalog.pipes.mapIndexed { i, p ->
                        ShopTileUi(
                            p.id, p.name.de,
                            locked = i > 3,
                            selected = p.id == "gold",
                            equipped = i == 0,
                            rare = false,
                            price = p.price,
                        )
                    },
                    name = "Gold",
                    desc = "",
                    action = ButtonUi("Kaufen · 2200", enabled = true),
                    actionIsBuy = true,
                    diceEnabled = true,
                    surprise = null,
                    rewardAd = null,
                    stylePass = null,
                    adPrivacy = false,
                    realBuy = null,
                    realBuyProductId = null,
                    billingBusy = false,
                ),
            ),
        )
    }

    @Test
    fun shopDealsTab() = shoot(
        "shop-deals",
        UiState(
            mode = GameMode.Ready,
            menu = Menu.Shop,
            progress = ProgressData(coins = 250),
            shop = ShopUi(
                category = ShopCategory.Deals,
                tab = ShopTab.Skin,
                selectedId = "sunny",
                tiles = emptyList(),
                name = "Angebote",
                desc = "",
                action = ButtonUi("Ausgewählt", enabled = false),
                actionIsBuy = false,
                diceEnabled = true,
                surprise = null,
                rewardAd = ButtonUi("▶ Anzeige ansehen · +30 Münzen (2/3 heute)"),
                stylePass = ButtonUi("[play] 1 Stunde alle Vögel & Welten testen · Anzeige (2/3 heute)"),
                adPrivacy = true,
                realBuy = null,
                realBuyProductId = null,
                removeAdsBuy = ButtonUi("Automatische Werbung dauerhaft entfernen · 3,59 €"),
                starterPackBuy = ButtonUi("Dauerhaft kaufen · 3,99 € Echtgeld"),
                starterPackOwned = false,
                dailyBoxAd = ButtonUi("[gift] Bonus-Kiste · Werbung"),
                billingBusy = false,
            ),
        ),
    )

    @Test
    fun leagueScreen() = shoot(
        "league",
        UiState(
            mode = GameMode.Ready,
            menu = Menu.Start,
            leagueOpen = true,
            progress = ProgressData(coins = 620),
            league = LeagueStanding(
                weekKey = "2026-W40",
                tier = LeagueTier.Gold,
                entries = listOf(
                    LeagueEntry("r1", "SkyHopper", 94, false),
                    LeagueEntry("player", "Du", 87, true),
                    LeagueEntry("r2", "FlapKing", 75, false),
                    LeagueEntry("r3", "PixelWing", 62, false),
                    LeagueEntry("r4", "CanyonAce", 48, false),
                    LeagueEntry("r5", "WindRunner", 31, false),
                ),
                playerRank = 2,
                playerScore = 87,
                daysLeft = 3,
                pendingReward = PendingLeagueReward("2026-W39", 1, LeagueTier.Silver, LeagueTier.Gold, 200),
            ),
        ),
    )

    @Test
    fun settingsModal() = shoot(
        "settings",
        UiState(
            mode = GameMode.Ready,
            menu = Menu.Start,
            settingsOpen = true,
            start = StartMenuUi(best = 87, firstRuns = false, adPrivacy = true),
        ),
    )

    @Test
    fun achievementsScreen() = shoot(
        "achievements",
        UiState(
            mode = GameMode.Ready,
            menu = Menu.Achievements,
            achievements = AchievementsUi(
                list = listOf(
                    AchievementUi("a1", "star", "Frühstarter", "Erreiche 50 Punkte", null, value = 50, goal = 50, reward = 20, done = true),
                    AchievementUi("a2", "trophy", "Sammler", "Besitze 5 Skins", null, value = 2, goal = 5, reward = 40, done = false),
                ),
            ),
        ),
    )
}

private fun skiaAvailable(): Boolean = try {
    androidx.compose.ui.graphics.Path()
    true
} catch (t: Throwable) {
    false
}
