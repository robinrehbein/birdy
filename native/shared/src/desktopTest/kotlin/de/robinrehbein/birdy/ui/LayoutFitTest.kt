package de.robinrehbein.birdy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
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
import kotlin.test.assertTrue

/**
 * Lays out the crowded states of every screen at small and tall phone sizes and checks that each
 * required button is composed, unclipped, inside the root, at least 44dp high and not on top of
 * another one. PNGs of the German and French renders go to `build/uitest/fit/`.
 */
class LayoutFitTest {
    private class Screen(val width: Int, val height: Int, val density: Float) {
        override fun toString() = "${width}x$height@$density"
    }

    private val screens = listOf(Screen(720, 1280, 2f), Screen(1080, 1920, 2.625f), Screen(1080, 2400, 2.625f))
    private val outDir = File("build/uitest/fit").apply { mkdirs() }

    private class Placed(val full: Rect, val visible: Rect)

    /** [required] maps the strings of a language to the button labels that must be fully visible. */
    private fun check(name: String, state: UiState, required: (TableStrings) -> List<String>) {
        val problems = mutableListOf<String>()
        for (screen in screens) for (lang in Lang.entries) {
            val strings = TableStrings(MemoryKeyValueStore(), lang.code).also { it.setLang(lang) }
            val placed = HashMap<String, Placed>()
            val image = ImageComposeScene(screen.width, screen.height, Density(screen.density)) {
                CompositionLocalProvider(
                    LocalButtonProbe provides { label, c ->
                        val size = Size(c.size.width.toFloat(), c.size.height.toFloat())
                        placed[label] = Placed(Rect(c.positionInRoot(), size), c.boundsInRoot())
                    },
                ) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF4EC0CA))) {
                        BirdyApp(state.copy(lang = lang), strings) {}
                    }
                }
            }.use { scene ->
                scene.render(0L)
                scene.render(16_000_000L)
                scene.render(2_000_000_000L)
            }
            if (lang == Lang.DE || lang == Lang.FR) {
                val png = image.encodeToData(EncodedImageFormat.PNG) ?: error("encode failed")
                File(outDir, "$name-${screen.width}x${screen.height}-${lang.code}.png").writeBytes(png.bytes)
            }
            val at = "$name $screen ${lang.code}"
            val minHeight = 44f * screen.density - 1f
            val labels = required(strings)
            for (label in labels) {
                val p = placed[label]
                if (p == null) {
                    problems += "$at: '$label' is not laid out"
                    continue
                }
                val f = p.full
                val v = p.visible
                if (f.left < -1f || f.top < -1f || f.right > screen.width + 1f || f.bottom > screen.height + 1f) {
                    problems += "$at: '$label' leaves the root: $f"
                }
                if (v.height < f.height - 1f || v.width < f.width - 1f) problems += "$at: '$label' is clipped: $v of $f"
                if (f.height < minHeight) problems += "$at: '$label' is only ${f.height / screen.density}dp high"
            }
            for (i in labels.indices) for (j in i + 1 until labels.size) {
                val a = placed[labels[i]]?.full ?: continue
                val b = placed[labels[j]]?.full ?: continue
                val o = a.intersect(b)
                if (o.width > 1f && o.height > 1f) problems += "$at: '${labels[i]}' overlaps '${labels[j]}'"
            }
        }
        assertTrue(problems.isEmpty(), "${problems.size} layout problems:\n" + problems.take(40).joinToString("\n"))
    }

    private fun shop(category: ShopCategory, tab: ShopTab, ui: (ShopUi) -> ShopUi = { it }) = UiState(
        mode = GameMode.Ready,
        menu = Menu.Shop,
        progress = ProgressData(coins = 2400),
        shop = ui(
            ShopUi(
                category = category,
                tab = tab,
                selectedId = "gold",
                tiles = Catalog.skins.mapIndexed { i, s ->
                    ShopTileUi(s.id, s.name.de, locked = i > 2, selected = s.id == "gold", equipped = i == 0, rare = s.rare, price = s.price)
                },
                name = "Goldvogel",
                desc = "",
                action = ButtonUi("Kaufen · 2000"),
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

    private val real = ButtonUi("Dauerhaft kaufen · 1,99 € Echtgeld")
    private val surprise = ButtonUi("[gift] Überraschung · 150")

    @Test
    fun shopBirdTabWithAllActions() = check(
        "shop-bird",
        shop(ShopCategory.Bird, ShopTab.Skin) { it.copy(realBuy = real, realBuyProductId = "gold", surprise = surprise) },
    ) { listOf("Kaufen · 2000", real.label, surprise.label, it.t("back")) }

    @Test
    fun shopEveryTab() {
        val desc = "+1,5 s unverwundbar pro Stufe · Stufe 0/5 – eine längere Beschreibung, die umbricht"
        for (category in ShopCategory.entries) {
            if (category == ShopCategory.Deals) continue
            for (tab in category.tabs) {
                check(
                    "shop-${tab.id}",
                    shop(category, tab) { it.copy(desc = desc, realBuy = real, realBuyProductId = "gold") },
                ) { listOf("Kaufen · 2000", real.label, it.t("back")) }
            }
        }
    }

    @Test
    fun shopDeals() = check(
        "shop-deals",
        shop(ShopCategory.Deals, ShopTab.Skin) {
            it.copy(
                rewardAd = ButtonUi("▶ Anzeige ansehen · +30 Münzen (2/3 heute)"),
                stylePass = ButtonUi("[play] 1 Stunde alle Vögel & Welten testen · Anzeige (2/3 heute)"),
                adPrivacy = true,
                removeAdsBuy = ButtonUi("Automatische Werbung dauerhaft entfernen · 3,59 €"),
                starterPackBuy = ButtonUi("Dauerhaft kaufen · 3,99 € Echtgeld"),
                dailyBoxAd = ButtonUi("[gift] Bonus-Kiste · Werbung"),
            )
        },
    ) { listOf(it.t("back")) }

    @Test
    fun gameOverWithEveryButton() {
        val double = ButtonUi("+15 Münzen (Werbung)")
        val boost = ButtonUi("[bolt] Start-Boost · Werbung")
        check(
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
                    achievementLines = listOf("[trophy] Erfolg: Frühstarter" to 20, "[star] Erfolg: Weltenbummler" to 150),
                    missionsSummary = "Missionen 1/3",
                    zoneReached = "Zone 4 erreicht: Blütenhain",
                    missions = emptyList(),
                    nextUnlock = NextUnlockUi(Kind.Skin, "sky", "Muster „Bäckchen“ jetzt freischaltbar! ›", percent = 100, ready = true),
                    doubleCoins = double,
                    startBoostAd = boost,
                    deathCause = "Zu tief: unten angestoßen",
                ),
            ),
        ) { listOf(double.label, boost.label, it.t("again"), it.t("shareScore"), it.t("menu")) }
    }

    @Test
    fun revive() = check(
        "revive",
        UiState(
            mode = GameMode.Dead,
            revive = ReviveUi("Weiterfliegen?", 72, ButtonUi("Werbung ansehen"), coins = false, decline = "Nein danke", declineLocked = false),
        ),
    ) { listOf("Werbung ansehen", "Nein danke") }

    @Test
    fun pause() = check("pause", UiState(mode = GameMode.Playing, paused = true, score = 128)) {
        listOf(it.t("continue"), it.t("menu"))
    }

    @Test
    fun settings() = check(
        "settings",
        UiState(mode = GameMode.Ready, settingsOpen = true, start = StartMenuUi(best = 87, firstRuns = false, adPrivacy = true)),
    ) { listOf(it.t("back")) }

    private val league = LeagueStanding(
        weekKey = "2026-W40",
        tier = LeagueTier.Gold,
        entries = List(10) { LeagueEntry("r$it", "SkyHopper$it", 94 - it, it == 1) },
        playerRank = 2,
        playerScore = 93,
        daysLeft = 3,
        pendingReward = PendingLeagueReward("2026-W39", 1, LeagueTier.Silver, LeagueTier.Gold, 200),
    )

    @Test
    fun leagueWithClaimBox() = check(
        "league",
        UiState(mode = GameMode.Ready, leagueOpen = true, progress = ProgressData(coins = 620), league = league),
    ) { listOf(it.t("leagueClaim", mapOf("n" to 200)), it.t("back")) }

    private val missions = List(3) { MissionUi("m$it", "Sammle 20 Münzen in einem einzigen Flug", 15, 14, 20, done = false) }

    @Test
    fun missionsModal() = check(
        "missions",
        UiState(mode = GameMode.Ready, missionsOpen = true, start = StartMenuUi(missions = missions, streakLabel = "Serie: 3 Tage")),
    ) { listOf(it.t("back")) }

    @Test
    fun achievements() = check(
        "achievements",
        UiState(
            mode = GameMode.Ready,
            menu = Menu.Achievements,
            achievements = AchievementsUi(
                List(12) { AchievementUi("a$it", "star", "Himmelsstürmer", "50 Punkte in einem Flug", null, 20, 50, 120, done = false) },
            ),
        ),
    ) { listOf(it.t("back")) }

    @Test
    fun startMenuWithEveryButton() {
        val gift = "[gift] Tagesgeschenk · +40"
        val box = ButtonUi("[gift] Bonus-Kiste · Werbung")
        val boost = ButtonUi("[bolt] Start-Boost · Werbung")
        check(
            "start",
            UiState(
                mode = GameMode.Ready,
                league = league,
                progress = ProgressData(coins = 420),
                start = StartMenuUi(best = 87, firstRuns = false, missions = missions, giftLabel = gift, dailyBoxAd = box, startBoostAd = boost),
            ),
        ) { listOf(gift, box.label, boost.label, it.t("play")) }
    }
}
