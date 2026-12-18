package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.audio.NullAudioOut
import de.robinrehbein.birdy.audio.Sfx
import de.robinrehbein.birdy.game.BirdyGame
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.RevivePay
import de.robinrehbein.birdy.game.ShopCategory
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.LocalProgressRepository
import de.robinrehbein.birdy.meta.LocalizedText
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.platform.Ads
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.Billing
import de.robinrehbein.birdy.platform.BillingStatus
import de.robinrehbein.birdy.platform.FakeClock
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import de.robinrehbein.birdy.platform.PlatformServices
import de.robinrehbein.birdy.platform.RewardKind
import de.robinrehbein.birdy.platform.ShareScoreFormatter
import de.robinrehbein.birdy.platform.StorageKeys
import de.robinrehbein.birdy.platform.StoreProduct
import de.robinrehbein.birdy.platform.StorePurchase
import de.robinrehbein.birdy.platform.purchase.ProductIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Wave2UiWiringTest {
    private class FullAds : Ads {
        override val status: StateFlow<AdsStatus> = MutableStateFlow(
            AdsStatus(supported = true, ready = RewardKind.entries.toSet(), interstitialReady = false, privacyOptionsRequired = true),
        )
        override fun init() = Unit
        override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) = onResult(true)
        override fun showInterstitial(onResult: (shown: Boolean) -> Unit) = onResult(false)
        override fun showPrivacyOptions() = Unit
    }

    private class FullBilling : Billing {
        override val status: StateFlow<BillingStatus> = MutableStateFlow(
            BillingStatus(
                supported = true,
                ready = true,
                products = mapOf(
                    ProductIds.REMOVE_ADS to StoreProduct(ProductIds.REMOVE_ADS, "3,59 €"),
                    ProductIds.STARTER_PACK to StoreProduct(ProductIds.STARTER_PACK, "3,99 €"),
                    "birdy_skin_sky" to StoreProduct("birdy_skin_sky", "0,99 €"),
                ),
            ),
        )
        override fun init(productIds: List<String>, onPurchase: (StorePurchase) -> Unit) = Unit
        override fun refresh() = Unit
        override fun launchPurchase(productId: String) = Unit
        override fun acknowledge(token: String, onDone: (ok: Boolean) -> Unit) = onDone(true)
    }

    @Test
    fun localizedTextUsesDeForGermanAndEnFallbackForAllOtherLanguages() {
        val text = LocalizedText("Stadtpark", "City Park")
        assertEquals("Stadtpark", text.get(Lang.DE))
        for (lang in Lang.entries) {
            if (lang != Lang.DE) {
                assertEquals("City Park", text.get(lang), "Expected English fallback for $lang")
            }
        }
        assertEquals("Golden Bird", Catalog.skins.first { it.id == "gold" }.name.get(Lang.JA))
    }

    @Test
    fun shareScoreFormatterUsesLocalizedShareChallengeForAllTenLanguages() {
        val store = MemoryKeyValueStore()
        val strings = TableStrings(store, "en-US")
        for (lang in Lang.entries) {
            strings.setLang(lang)
            val newBest = ShareScoreFormatter.format(77, 77, isNewBest = true, lang = lang, strings = strings)
            assertTrue("77" in newBest && ShareScoreFormatter.STORE_URL in newBest, "newBest failed for $lang: $newBest")

            val normal = ShareScoreFormatter.format(42, 99, isNewBest = false, lang = lang, strings = strings)
            assertTrue("42" in normal && "99" in normal && ShareScoreFormatter.STORE_URL in normal, "normal failed for $lang: $normal")
        }
    }

    @Test
    fun shopCategoriesStarterPackDailyBoxAndFiveLevelUpgradesAreWired() {
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to """{"coins":800,"best":15,"runs":4,"tutorialDone":true}"""),
        )
        val clock = FakeClock(millis = 1_790_000_000_000L, day = LocalDay(2026, 9, 28))
        val services = PlatformServices(store, clock, RecordingHaptics(), NullAudioOut, FullAds(), FullBilling(), deviceLanguage = "en-US")
        val progress = LocalProgressRepository(store, clock)
        val strings = TableStrings(store, "en-US")
        val game = BirdyGame(services, FakeRenderer(), progress, strings, FakeAudio(), Random(1))
        game.onSurfaceChanged(1080, 2400)
        game.frame(0L)

        // Start menu exposes StartBoost and DailyBox when ads are ready and runs >= 2.
        assertNotNull(game.ui.value.start.startBoostAd)
        assertNotNull(game.ui.value.start.dailyBoxAd)

        game.post(UiCommand.OpenShop(true))
        game.flush()
        assertEquals(ShopCategory.Bird, game.ui.value.shop?.category)

        game.post(UiCommand.SelectShopCategory(ShopCategory.Style))
        game.flush()
        assertEquals(ShopCategory.Style, game.ui.value.shop?.category)
        assertEquals(ShopTab.Trail, game.ui.value.shop?.tab)

        game.post(UiCommand.SelectShopCategory(ShopCategory.Power))
        game.flush()
        assertEquals(ShopCategory.Power, game.ui.value.shop?.category)
        assertEquals(ShopTab.Upgrade, game.ui.value.shop?.tab)
        assertEquals(5, game.ui.value.shop?.tiles?.size)
        assertTrue(game.ui.value.shop?.tiles?.any { it.id == "coins" && it.maxLevel == 5 } == true)

        game.post(UiCommand.SelectShopCategory(ShopCategory.Deals))
        game.flush()
        val deals = assertNotNull(game.ui.value.shop)
        assertEquals(ShopCategory.Deals, deals.category)
        assertNotNull(deals.starterPackBuy)
        assertFalse(deals.starterPackOwned)
        assertNotNull(deals.removeAdsBuy)
        assertNotNull(deals.dailyBoxAd)

        // Grant starter pack -> marks owned and grants 500 coins.
        assertEquals(true, progress.grantPaidProduct(ProductIds.STARTER_PACK))
        game.post(UiCommand.PurchaseGranted)
        game.flush()
        assertTrue(game.ui.value.shop?.starterPackOwned == true)
        assertEquals(1300, game.ui.value.progress.coins)
    }

    @Test
    fun hudProgressComboFeverModalsAndReviveLockAreExposedInUiState() {
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to """{"coins":200,"best":20,"runs":6,"tutorialDone":true}"""),
        )
        val clock = FakeClock(millis = 1_790_000_000_000L, day = LocalDay(2026, 9, 28))
        val services = PlatformServices(store, clock, RecordingHaptics(), NullAudioOut, FullAds(), null, deviceLanguage = "en-US")
        val progress = LocalProgressRepository(store, clock)
        val strings = TableStrings(store, "en-US")
        val game = BirdyGame(services, FakeRenderer(), progress, strings, FakeAudio(), Random(2))
        game.onSurfaceChanged(1080, 2400)
        game.frame(0L)

        // Open Settings and League modals, verify Back closes them cleanly.
        assertNotNull(game.ui.value.league)
        game.post(UiCommand.OpenSettings(true))
        game.flush()
        assertTrue(game.ui.value.settingsOpen)
        game.post(UiCommand.Back)
        game.flush()
        assertFalse(game.ui.value.settingsOpen)

        game.post(UiCommand.OpenLeague(true))
        game.flush()
        assertTrue(game.ui.value.leagueOpen)
        game.post(UiCommand.Back)
        game.flush()
        assertFalse(game.ui.value.leagueOpen)

        // Start a run and check zoneProgress, comboMultiplier, and feverActive.
        game.post(UiCommand.Play)
        game.flush()
        game.sim.debug.setGod(true)
        game.post(UiCommand.Touch(0.5f, 0.5f))
        game.flush()

        game.sim.state.score = 4
        game.sim.state.nearChain = Tuning.FEVER_CHAIN
        game.flush()
        assertEquals(0.4f, game.ui.value.zoneProgress, 0.001f)
        assertEquals(3, game.ui.value.comboMultiplier)
        assertTrue(game.ui.value.feverActive)

        // Crash near record -> ReviveUi.declineLocked tracks 0.6s lock.
        game.sim.debug.setGod(false)
        game.sim.clearTrack()
        game.sim.state.lastGateZ = -1000.0
        game.sim.state.score = 18
        game.sim.state.y = 5.0
        game.sim.debug.scriptedRow(-0.5, listOf(null, null, null))
        var t = 0.0
        while (game.ui.value.revive == null && t < 1.5) {
            game.advance(1.0 / 30)
            t += 1.0 / 30
        }
        val lockedUi = assertNotNull(game.ui.value.revive)
        assertTrue(lockedUi.declineLocked)
        game.advance(Tuning.REVIVE_DECLINE_LOCK + 0.05)
        val unlockedUi = assertNotNull(game.ui.value.revive)
        assertFalse(unlockedUi.declineLocked)
        game.post(UiCommand.ReviveDecline)
        game.flush()
        assertNull(game.ui.value.revive)
        assertEquals(GameMode.Over, game.ui.value.mode)
    }

    @Test
    fun feverModeSyncsAudioHypeAndPowerEventsTriggerHaptics() {
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to """{"coins":200,"best":20,"runs":6,"tutorialDone":true}"""),
        )
        val clock = FakeClock(millis = 1_790_000_000_000L, day = LocalDay(2026, 9, 28))
        val haptics = RecordingHaptics()
        val audio = FakeAudio()
        val services = PlatformServices(store, clock, haptics, NullAudioOut, FullAds(), null, deviceLanguage = "en-US")
        val progress = LocalProgressRepository(store, clock)
        val strings = TableStrings(store, "en-US")
        val game = BirdyGame(services, FakeRenderer(), progress, strings, audio, Random(3))
        game.onSurfaceChanged(1080, 2400)
        game.frame(0L)

        game.post(UiCommand.Play)
        game.flush()
        game.post(UiCommand.Touch(0.5f, 0.5f))
        game.flush()

        // Reaching Fever chain enables music hype and fires a celebratory haptic pulse.
        audio.log.clear()
        haptics.calls.clear()
        game.sim.state.nearChain = Tuning.FEVER_CHAIN
        game.game.inject(GameEvent.NearMiss(Tuning.FEVER_CHAIN, 3, fever = true))
        assertEquals("hype:true", audio.log.lastOrNull { it.startsWith("hype:") }, "Fever mode should enable music hype")
        assertTrue(haptics.calls.contains(24), "Fever entry should buzz")

        // Losing the chain on a normal pipe pass turns hype back off when Star is inactive.
        game.sim.state.nearChain = 0
        game.game.inject(GameEvent.Point(5))
        assertEquals("hype:false", audio.log.lastOrNull { it.startsWith("hype:") }, "Losing Fever without Star should turn hype off")

        // PowerUp, Bounce, and ZoneEntered trigger tactile haptics.
        haptics.calls.clear()
        game.game.inject(GameEvent.PowerUp(PowerType.Magnet))
        game.game.inject(GameEvent.Bounce)
        game.game.inject(GameEvent.ZoneEntered(1))
        assertTrue(haptics.calls.contains(18), "PowerUp should buzz")
        assertTrue(haptics.calls.contains(16), "Bounce should buzz")
        assertTrue(haptics.calls.contains(14), "ZoneEntered should buzz")
        assertTrue(audio.sfxLog.contains(Sfx.Bounce))
    }

    @Test
    fun purchaseGrantedClearsBillingBusySoFollowUpPurchasesWork() {
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to """{"coins":200,"best":10,"runs":4,"tutorialDone":true}"""),
        )
        val clock = FakeClock(millis = 1_790_000_000_000L, day = LocalDay(2026, 9, 28))
        val services = PlatformServices(store, clock, RecordingHaptics(), NullAudioOut, FullAds(), FullBilling(), deviceLanguage = "en-US")
        val progress = LocalProgressRepository(store, clock)
        val strings = TableStrings(store, "en-US")
        val game = BirdyGame(services, FakeRenderer(), progress, strings, FakeAudio(), Random(4))
        game.onSurfaceChanged(1080, 2400)
        game.frame(0L)

        game.post(UiCommand.OpenShop(true))
        game.post(UiCommand.SelectShopCategory(ShopCategory.Deals))
        game.flush()
        assertFalse(game.ui.value.shop?.billingBusy == true)

        game.post(UiCommand.BuyReal(ProductIds.REMOVE_ADS))
        game.flush()
        assertTrue(game.ui.value.shop?.billingBusy == true)

        game.post(UiCommand.PurchaseGranted)
        game.flush()
        assertFalse(game.ui.value.shop?.billingBusy == true, "PurchaseGranted must clear billingBusy")
    }

    @Test
    fun backgroundResumeResetsFrameDeltaClock() {
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to """{"coins":100,"best":10,"runs":4,"tutorialDone":true}"""),
        )
        val clock = FakeClock(millis = 1_790_000_000_000L, day = LocalDay(2026, 9, 28))
        val services = PlatformServices(store, clock, RecordingHaptics(), NullAudioOut, FullAds(), null, deviceLanguage = "en-US")
        val progress = LocalProgressRepository(store, clock)
        val strings = TableStrings(store, "en-US")
        val game = BirdyGame(services, FakeRenderer(), progress, strings, FakeAudio(), Random(5))
        game.onSurfaceChanged(1080, 2400)
        game.frame(1_000_000_000L)
        game.frame(1_016_666_666L)
        val beforeMs = game.game.realTimeMs

        // Simulate 10 minutes in background via handleWhileStopped(AppVisible(false)).
        game.handleWhileStopped(UiCommand.AppVisible(false))
        game.frame(601_016_666_666L)
        assertEquals(beforeMs, game.game.realTimeMs, 1e-3, "First frame after resume should not inject 600s delta")
    }

    @Test
    fun openMissionsAndBackDismissesWithoutExiting() {
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to """{"coins":100,"best":10,"runs":4,"tutorialDone":true}"""),
        )
        val clock = FakeClock(millis = 1_790_000_000_000L, day = LocalDay(2026, 9, 28))
        val services = PlatformServices(store, clock, RecordingHaptics(), NullAudioOut, FullAds(), null, deviceLanguage = "en-US")
        val progress = LocalProgressRepository(store, clock)
        val strings = TableStrings(store, "en-US")
        val game = BirdyGame(services, FakeRenderer(), progress, strings, FakeAudio(), Random(6))
        game.onSurfaceChanged(1080, 2400)
        game.frame(0L)

        game.post(UiCommand.OpenMissions(true))
        game.flush()
        assertTrue(game.ui.value.missionsOpen)

        game.post(UiCommand.Back)
        game.flush()
        assertFalse(game.ui.value.missionsOpen, "Back should close Daily Missions modal instead of exiting")
        assertNull(game.pollEffect(), "Back while missionsOpen should not emit ExitApp")
    }
}
