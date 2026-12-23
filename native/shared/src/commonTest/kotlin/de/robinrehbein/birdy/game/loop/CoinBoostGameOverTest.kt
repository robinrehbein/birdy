package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.platform.Ads
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.RewardKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

/** The game over shows, offers and doubles exactly what the wallet got for the run (Coin Boost included). */
class CoinBoostGameOverTest {
    private class AllAds : Ads {
        override val status: StateFlow<AdsStatus> =
            MutableStateFlow(AdsStatus(supported = true, ready = RewardKind.entries.toSet()))
        override fun init() = Unit
        override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) = Unit
        override fun showInterstitial(onResult: (shown: Boolean) -> Unit) = Unit
        override fun showPrivacyOptions() = Unit
    }

    private fun gameOver(coins: Int, level: Int): Pair<LoopHarness, Int> {
        val h = LoopHarness(
            progressJson = """{"coins":0,"best":20,"runs":6,"tutorialDone":true,"upgrades":{"coins":$level}}""",
            ads = AllAds(),
        )
        h.startRun()
        h.state.coins = coins
        h.sim.showGameOver()
        h.frame()
        val result = h.ui.gameOver!!.result
        val rewards = result.completed.sumOf { it.reward } + result.achievements.sumOf { it.reward }
        return h to h.progress.data.value.coins - rewards
    }

    @Test
    fun boostedRunShowsOffersAndPaysTheCreditedCoins() {
        val (h, credited) = gameOver(coins = 40, level = 2) // x1.4
        assertEquals(56, credited)
        assertEquals(56, h.ui.gameOver!!.coins)
        assertEquals(56, h.ui.gameOverUi!!.coins)
        assertEquals(h.game.strings.t("doubleCoinsAd", mapOf("n" to 56)), h.ui.gameOverUi!!.doubleCoins!!.label)

        val wallet = h.progress.data.value.coins
        h.post(UiCommand.RequestRewardedAd(RewardKind.DoubleCoins))
        h.post(UiCommand.RewardResult(RewardKind.DoubleCoins, true))
        assertEquals(wallet + 56, h.progress.data.value.coins)
        assertEquals(4, h.progress.doubleCoinsAdsLeft)
        // A repeated result pays nothing and uses no further slot.
        h.post(UiCommand.RewardResult(RewardKind.DoubleCoins, true))
        assertEquals(wallet + 56, h.progress.data.value.coins)
        assertEquals(4, h.progress.doubleCoinsAdsLeft)
    }

    @Test
    fun withoutTheUpgradeNothingChanges() {
        val (h, credited) = gameOver(coins = 40, level = 0)
        assertEquals(40, credited)
        assertEquals(40, h.ui.gameOverUi!!.coins)
    }
}
