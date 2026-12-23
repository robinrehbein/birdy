package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiEffect
import de.robinrehbein.birdy.platform.Ads
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.RewardKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewFindingsTest {
    private class AllAds : Ads {
        override val status: StateFlow<AdsStatus> =
            MutableStateFlow(AdsStatus(supported = true, ready = RewardKind.entries.toSet()))
        override fun init() = Unit
        override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) = Unit
        override fun showInterstitial(onResult: (shown: Boolean) -> Unit) = Unit
        override fun showPrivacyOptions() = Unit
    }

    @Test
    fun leavingTheTutorialIsNoRunAndTheRestartShowsNoSwipeHint() {
        val h = LoopHarness(progressJson = """{"coins":0,"best":0,"runs":0,"tutorialDone":false}""")
        assertTrue(h.state.tutorialActive)
        h.post(UiCommand.Touch(0.5f, 0.5f))
        h.post(UiCommand.TouchUp)
        h.frames(0.3)
        assertTrue(h.state.runTime > 0)
        h.post(UiCommand.Back)
        h.post(UiCommand.GoToMenu)
        assertEquals(0, h.progress.data.value.runs)
        h.post(UiCommand.Play)
        assertTrue(h.state.tutorialActive)
        h.frames(1.2)
        assertNull(h.ui.toast)
    }

    @Test
    fun doubleTapRequestsAMenuAdOnceUntilItIsAnswered() {
        for (kind in listOf(RewardKind.StartBoost, RewardKind.DailyBox)) {
            val h = LoopHarness(ads = AllAds())
            fun requests() = generateSequence { h.game.pollEffect() }.count { it == UiEffect.ShowRewardedAd(kind) }
            requests()
            h.post(UiCommand.RequestRewardedAd(kind))
            h.post(UiCommand.RequestRewardedAd(kind))
            assertEquals(1, requests(), "$kind")
            h.post(UiCommand.RewardResult(kind, false))
            h.post(UiCommand.RequestRewardedAd(kind))
            assertEquals(1, requests(), "$kind can be asked again")
        }
    }
}
