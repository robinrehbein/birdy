package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.platform.Ads
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.RewardKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A start boost earned with an ad survives an app restart until a run uses it. */
class StartBoostPersistenceTest {
    private class AllAds : Ads {
        override val status: StateFlow<AdsStatus> =
            MutableStateFlow(AdsStatus(supported = true, ready = RewardKind.entries.toSet()))
        override fun init() = Unit
        override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) = Unit
        override fun showInterstitial(onResult: (shown: Boolean) -> Unit) = Unit
        override fun showPrivacyOptions() = Unit
    }

    private fun relaunch(h: LoopHarness): LoopHarness = LoopHarness(ads = AllAds(), stored = h.store.map)

    @Test
    fun earnedBoostSurvivesARestartAndIsUsedOnce() {
        val h = LoopHarness(ads = AllAds())
        h.post(UiCommand.RequestRewardedAd(RewardKind.StartBoost))
        h.post(UiCommand.RewardResult(RewardKind.StartBoost, true))
        assertTrue(h.ui.start.startBoostArmed)

        val second = relaunch(h)
        assertTrue(second.ui.start.startBoostArmed)
        second.startRun()
        assertTrue(second.state.power(PowerType.Magnet) > 0)

        val third = relaunch(second)
        assertFalse(third.ui.start.startBoostArmed)
        third.startRun()
        assertEquals(0.0, third.state.power(PowerType.Magnet))
    }

    @Test
    fun leavingBeforeTheFirstFlapKeepsTheBoost() {
        val h = LoopHarness(ads = AllAds())
        h.post(UiCommand.RequestRewardedAd(RewardKind.StartBoost))
        h.post(UiCommand.RewardResult(RewardKind.StartBoost, true))
        h.post(UiCommand.Play)
        assertTrue(relaunch(h).ui.start.startBoostArmed)
    }
}
