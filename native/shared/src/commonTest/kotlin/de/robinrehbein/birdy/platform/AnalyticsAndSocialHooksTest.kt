package de.robinrehbein.birdy.platform

import de.robinrehbein.birdy.audio.NullAudioOut
import de.robinrehbein.birdy.game.BirdyGame
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiEffect
import de.robinrehbein.birdy.game.loop.FakeAudio
import de.robinrehbein.birdy.game.loop.FakeRenderer
import de.robinrehbein.birdy.game.loop.RecordingHaptics
import de.robinrehbein.birdy.meta.KeyEchoStrings
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.LocalProgressRepository
import de.robinrehbein.birdy.platform.purchase.ProductIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnalyticsAndSocialHooksTest {
    private class RecordingAnalytics : Analytics {
        val events = ArrayList<Pair<String, Map<String, Any?>>>()
        override fun logEvent(name: String, params: Map<String, Any?>) {
            events += name to params
        }
    }

    private class FakeAds(ready: Set<RewardKind>, val earnOnShow: Boolean = true) : Ads {
        override val status: StateFlow<AdsStatus> = MutableStateFlow(
            AdsStatus(supported = true, ready = ready, interstitialReady = true),
        )
        override fun init() = Unit
        override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) = onResult(earnOnShow)
        override fun showInterstitial(onResult: (shown: Boolean) -> Unit) = onResult(true)
        override fun showPrivacyOptions() = Unit
    }

    @Test
    fun reviewGateRequiresMinNewBestsAndRespects30DayCooldown() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(millis = 1_000_000L)
        val gate = ReviewGate(store, clock)

        gate.onNewBest(0) // ignored
        assertFalse(gate.shouldRequestReview())

        gate.onNewBest(5)
        assertEquals(1, gate.bestCount)
        assertFalse(gate.shouldRequestReview())

        gate.onNewBest(12)
        assertEquals(2, gate.bestCount)
        assertTrue(gate.shouldRequestReview())

        gate.markRequested()
        assertFalse(gate.shouldRequestReview())

        // Persisted across restarts.
        val restored = ReviewGate(store, clock)
        assertFalse(restored.shouldRequestReview())

        // 29 days later -> still blocked.
        clock.millis += 29L * ReviewGate.DAY_MS
        assertFalse(restored.shouldRequestReview())

        // 30 days later -> eligible again.
        clock.millis += 1L * ReviewGate.DAY_MS
        assertTrue(restored.shouldRequestReview())
    }

    @Test
    fun shareScoreFormatterIncludesScoreBestAndPlayStoreUrl() {
        val deNew = ShareScoreFormatter.format(42, 42, isNewBest = true, lang = Lang.DE)
        assertTrue("42" in deNew && ShareScoreFormatter.STORE_URL in deNew)

        val enNormal = ShareScoreFormatter.format(15, 30, isNewBest = false, lang = Lang.EN)
        assertTrue("15" in enNormal && "30" in enNormal && ShareScoreFormatter.STORE_URL in enNormal)
    }

    @Test
    fun sessionLogsAnalyticsTriggersReviewShareAndDailyBoxStartBoost() {
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to """{"coins":500,"best":5,"runs":2,"tutorialDone":true}"""),
        )
        val clock = FakeClock(millis = 1_000_000L, day = LocalDay(2026, 9, 29))
        val analytics = RecordingAnalytics()
        val ads = FakeAds(setOf(RewardKind.StartBoost, RewardKind.DailyBox, RewardKind.Coins, RewardKind.Revive))
        val services = PlatformServices(
            storage = store,
            clock = clock,
            haptics = RecordingHaptics(),
            audioOut = NullAudioOut,
            ads = ads,
            billing = null,
            deviceLanguage = "de-DE",
            analytics = analytics,
        )
        val progress = LocalProgressRepository(store, clock)
        val game = BirdyGame(services, FakeRenderer(), progress, KeyEchoStrings(), FakeAudio(), Random(7))
        game.onSurfaceChanged(1080, 2400)
        game.frame(0L)

        // Shop open + skin purchase logs shop_open + skin_unlocked.
        game.post(UiCommand.OpenShop(true))
        game.flush()
        game.post(UiCommand.ShopItem(Kind.Skin, "sky"))
        game.flush()
        game.post(UiCommand.ShopAction)
        game.flush()
        assertTrue(analytics.events.any { it.first == AnalyticsEvents.SHOP_OPEN })
        assertTrue(analytics.events.any {
            it.first == AnalyticsEvents.SKIN_UNLOCKED && it.second["skin_id"] == "sky"
        })
        game.post(UiCommand.OpenShop(false))
        game.flush()

        // DailyBox rewarded ad grants 50 coins once per day.
        val coinsBeforeBox = game.progress.data.value.coins
        game.post(UiCommand.RequestRewardedAd(RewardKind.DailyBox))
        game.flush()
        assertEquals(UiEffect.ShowRewardedAd(RewardKind.DailyBox), game.pollEffect())
        game.post(UiCommand.RewardResult(RewardKind.DailyBox, earned = true))
        game.flush()
        assertEquals(coinsBeforeBox + LocalProgressRepository.DAILY_BOX_COINS, game.progress.data.value.coins)
        assertFalse(game.progress.dailyBoxAvailable())
        assertTrue(analytics.events.any {
            it.first == AnalyticsEvents.AD_IMPRESSION && it.second["placement"] == "dailybox"
        })

        // StartBoost rewarded ad arms Magnet for the next run's first flap.
        game.post(UiCommand.RequestRewardedAd(RewardKind.StartBoost))
        game.flush()
        assertEquals(UiEffect.ShowRewardedAd(RewardKind.StartBoost), game.pollEffect())
        game.post(UiCommand.RewardResult(RewardKind.StartBoost, earned = true))
        game.flush()

        game.post(UiCommand.Play)
        game.flush()
        game.post(UiCommand.Touch(0.5f, 0.5f))
        game.flush()
        assertTrue(game.sim.state.power(PowerType.Magnet) > 0.0)
        assertTrue(analytics.events.any { it.first == AnalyticsEvents.RUN_START })

        // Two new bests trigger RequestReview effect and review_requested analytics.
        game.sim.state.score = 10
        game.sim.showGameOver()
        game.game.routeEvents()
        game.flush()
        assertTrue(analytics.events.any { it.first == AnalyticsEvents.RUN_END && it.second["score"] == 10 })

        // Share score emits ShareScore effect + analytics.
        game.post(UiCommand.ShareScore)
        game.flush()
        val shareEffect = game.pollEffect() as UiEffect.ShareScore
        assertEquals(10, shareEffect.score)
        assertTrue(shareEffect.isNewBest)
        assertTrue(analytics.events.any { it.first == AnalyticsEvents.SHARE_SCORE && it.second["score"] == 10 })

        // Second new best -> RequestReview emitted (since interstitial pacing not triggered on 2 runs < 3 and < 90s).
        clock.millis += 1000L
        game.post(UiCommand.Restart)
        game.flush()
        game.sim.state.score = 20
        game.sim.showGameOver()
        game.game.routeEvents()
        game.flush()
        val effects = generateSequence { game.pollEffect() }.toList()
        assertTrue(UiEffect.RequestReview in effects, "Expected RequestReview after 2nd new best, got $effects")
        assertTrue(analytics.events.any { it.first == AnalyticsEvents.REVIEW_REQUESTED })

        // Starter pack grants adFree and affects reviveOption.
        assertTrue(game.progress.grantPaidProduct(ProductIds.STARTER_PACK) == true)
        assertTrue(ProductIds.isAdFree(game.progress.data.value.paidProducts))
        assertEquals(GameMode.Over, game.sim.state.mode)
    }
}
