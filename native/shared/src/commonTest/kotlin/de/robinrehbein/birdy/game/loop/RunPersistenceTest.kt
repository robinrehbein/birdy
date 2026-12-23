package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiEffect
import de.robinrehbein.birdy.platform.Ads
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.RewardKind
import de.robinrehbein.birdy.platform.StorageKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A run that never reaches its game over (left from pause, process killed in a revive ad) counts exactly once. */
class RunPersistenceTest {
    private class AllAds : Ads {
        override val status: StateFlow<AdsStatus> =
            MutableStateFlow(AdsStatus(supported = true, ready = RewardKind.entries.toSet()))
        override fun init() = Unit
        override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) = Unit
        override fun showInterstitial(onResult: (shown: Boolean) -> Unit) = Unit
        override fun showPrivacyOptions() = Unit
    }

    private fun relaunch(h: LoopHarness) =
        LoopHarness(progressJson = h.store.getString(StorageKeys.PROGRESS)!!, ads = AllAds())

    /** A new process on the whole storage of [h], league included. */
    private fun relaunchOn(h: LoopHarness, day: LocalDay = h.clock.day) =
        LoopHarness(ads = AllAds(), stored = h.store.map, day = day)

    /** Record 20: scores 25 with 12 coins, crashes and accepts the ad revive. */
    private fun inReviveAd(day: LocalDay = LocalDay(2026, 1, 1)): LoopHarness {
        val h = LoopHarness(ads = AllAds(), day = day)
        h.startRun(god = false)
        h.sim.clearTrack()
        h.state.lastGateZ = -1000.0
        h.state.score = 25
        h.state.coins = 12
        h.state.y = 5.0
        h.sim.debug.scriptedRow(-0.5, listOf(null, null, null))
        h.frames(0.8)
        assertNotNull(h.state.revive)
        h.post(UiCommand.ReviveAccept)
        assertEquals(UiEffect.ShowRewardedAd(RewardKind.Revive), generateSequence { h.game.pollEffect() }.last())
        return h
    }

    @Test
    fun leavingFromPauseSavesTheRunOnce() {
        val h = LoopHarness()
        h.startRun()
        h.state.score = 25
        h.state.coins = 12
        val coinsTotal = h.progress.data.value.stats.coinsTotal
        h.post(UiCommand.Back)
        assertTrue(h.state.paused)
        h.post(UiCommand.GoToMenu)
        val d = h.progress.data.value
        assertEquals(GameMode.Ready, h.state.mode)
        assertEquals(25, d.best)
        assertEquals(7, d.runs)
        assertEquals(coinsTotal + 12, d.stats.coinsTotal)
        assertTrue(d.coins >= 512)
        assertEquals(25, h.ui.league?.playerScore)
        assertNull(h.ui.gameOverUi)
        assertTrue(generateSequence { h.game.pollEffect() }.none(), "leaving never opens an ad or prompt")

        h.post(UiCommand.GoToMenu)
        assertEquals(d, h.progress.data.value, "saved once")
        assertEquals(d.coins, relaunch(h).progress.data.value.coins)
    }

    @Test
    fun leavingBeforeTheFirstFlapIsNoRun() {
        val h = LoopHarness()
        h.post(UiCommand.Play)
        h.post(UiCommand.Back)
        h.post(UiCommand.GoToMenu)
        assertEquals(6, h.progress.data.value.runs)
    }

    @Test
    fun leavingTheGameOverDoesNotSaveAgain() {
        val h = LoopHarness()
        h.startRun()
        h.sim.showGameOver()
        h.frame()
        val d = h.progress.data.value
        h.post(UiCommand.GoToMenu)
        assertEquals(d, h.progress.data.value)
    }

    @Test
    fun processDeathDuringTheReviveAdStillCreditsTheRun() {
        val h = inReviveAd()
        assertEquals(6, h.progress.data.value.runs, "not credited while the run can still go on")
        val again = relaunch(h)
        val d = again.progress.data.value
        assertEquals(25, d.best)
        assertEquals(7, d.runs)
        assertEquals(12, d.stats.coinsTotal)
        assertTrue(d.coins >= 512)
        val third = relaunch(again).progress.data.value
        assertEquals(7, third.runs, "credited once")
        assertEquals(d.coins, third.coins)
    }

    @Test
    fun aRevivedRunCountsOnceWithItsFinalResult() {
        val h = inReviveAd()
        h.post(UiCommand.RewardResult(RewardKind.Revive, true))
        assertEquals(GameMode.Playing, h.state.mode)
        h.state.score = 30
        h.state.coins = 20
        h.sim.showGameOver()
        h.frame()
        val d = h.progress.data.value
        assertEquals(30, d.best)
        assertEquals(7, d.runs)
        assertEquals(20, d.stats.coinsTotal)
        val again = relaunch(h).progress.data.value
        assertEquals(7, again.runs)
        assertEquals(d.coins, again.coins)
    }

    @Test
    fun aFailedReviveAdCountsTheRunOnce() {
        val h = inReviveAd()
        h.post(UiCommand.RewardResult(RewardKind.Revive, false))
        assertEquals(GameMode.Over, h.state.mode)
        assertEquals(7, h.progress.data.value.runs)
        assertEquals(12, h.progress.data.value.stats.coinsTotal)
        assertEquals(7, relaunch(h).progress.data.value.runs)
    }

    // --- weekly league: one run, one week ---

    @Test
    fun aRevivedRunCrossingMondayCountsOnlyInTheWeekItEnds() {
        val h = inReviveAd(SUNDAY)
        h.clock.day = MONDAY
        h.post(UiCommand.RewardResult(RewardKind.Revive, true))
        h.state.score = 30
        h.sim.showGameOver()
        h.frame()
        val league = assertNotNull(h.ui.league)
        assertEquals("2026-W02", league.weekKey)
        assertEquals(30, league.playerScore)
        assertNull(league.pendingReward, "last week had no finished run")
    }

    @Test
    fun aRecoveredRunCountsInTheWeekItWasFlown() {
        val again = relaunchOn(inReviveAd(SUNDAY), MONDAY)
        val league = assertNotNull(again.ui.league)
        assertEquals("2026-W02", league.weekKey)
        assertEquals(0, league.playerScore)
        val reward = assertNotNull(league.pendingReward)
        assertEquals("2026-W01", reward.weekKey)
        assertEquals(1, reward.finalRank)
        assertEquals(league, relaunchOn(again).ui.league, "counted once")
    }

    @Test
    fun aRecoveredRunStillCountsInTheRunningWeek() {
        val again = relaunchOn(inReviveAd())
        assertEquals(25, again.ui.league?.playerScore)
        assertEquals(7, again.progress.data.value.runs)
    }

    /** Earlier versions recorded the league score when the ad was accepted and stored no week. */
    @Test
    fun aPendingRunOfAnOlderVersionIsNotCountedInAnotherWeek() {
        val h = LoopHarness(
            progressJson = """{"coins":500,"best":20,"runs":6,"tutorialDone":true,"pendingRun":{"score":25,"coins":12}}""",
            stored = mapOf(StorageKeys.LEAGUE_STATE to """{"weekKey":"2026-W01","weeklyBest":25}"""),
            day = MONDAY,
        )
        assertEquals(25, h.progress.data.value.best)
        assertEquals(7, h.progress.data.value.runs)
        assertEquals(0, h.ui.league?.playerScore)
        assertEquals("2026-W01", h.ui.league?.pendingReward?.weekKey)
    }

    // --- process killed in the background ---

    /** As MainActivity.onPause does: at once, no further frame runs. */
    private fun background(h: LoopHarness) = h.game.handleWhileStopped(UiCommand.AppVisible(false))

    private fun flying(day: LocalDay = LocalDay(2026, 1, 1)): LoopHarness {
        val h = LoopHarness(ads = AllAds(), day = day)
        h.startRun()
        h.frame()
        h.state.score = 25
        h.state.coins = 12
        return h
    }

    private fun crash(h: LoopHarness) {
        h.sim.debug.setGod(false)
        h.sim.clearTrack()
        h.state.lastGateZ = -1000.0
        h.state.y = 5.0
        h.sim.debug.scriptedRow(-0.5, listOf(null, null, null))
    }

    /** The process of [h] dies now: the next launch credits the run, the one after that nothing more. */
    private fun assertCreditedOnce(h: LoopHarness, score: Int = 25, coins: Int = 12) {
        assertEquals(6, h.progress.data.value.runs, "not credited while the run can still go on")
        val again = relaunchOn(h)
        val d = again.progress.data.value
        assertEquals(score, d.best)
        assertEquals(7, d.runs)
        assertEquals(coins, d.stats.coinsTotal)
        assertEquals(score, again.ui.league?.playerScore)
        assertNull(d.pendingRun)
        val third = relaunchOn(again).progress.data.value
        assertEquals(7, third.runs)
        assertEquals(d.coins, third.coins)
    }

    @Test
    fun aRunKilledInTheBackgroundIsCreditedAtTheNextLaunch() {
        val h = flying()
        background(h)
        assertTrue(h.state.paused)
        assertCreditedOnce(h)
    }

    @Test
    fun aPausedRunKilledInTheBackgroundIsCreditedAtTheNextLaunch() {
        val h = flying()
        h.post(UiCommand.SetPaused(true))
        background(h)
        assertCreditedOnce(h)
    }

    @Test
    fun progressAfterAReviveSurvivesTheProcess() {
        val h = inReviveAd()
        background(h) // the ad covers the game
        h.post(UiCommand.AppVisible(true))
        h.post(UiCommand.RewardResult(RewardKind.Revive, true))
        h.state.score = 40
        h.state.coins = 21
        background(h)
        assertCreditedOnce(h, score = 40, coins = 21)
    }

    @Test
    fun theDeathFreezeAndTheReviveOfferSurviveTheProcess() {
        val h = flying()
        crash(h)
        while (h.state.mode == GameMode.Playing) h.frame()
        assertEquals(GameMode.Dead, h.state.mode)
        background(h)
        assertCreditedOnce(h)

        h.post(UiCommand.AppVisible(true))
        h.frames(0.8)
        assertNotNull(h.state.revive)
        background(h)
        assertCreditedOnce(h)

        h.post(UiCommand.AppVisible(true))
        h.post(UiCommand.Back) // declines
        assertEquals(GameMode.Over, h.state.mode)
        assertEquals(7, h.progress.data.value.runs)
        assertEquals(h.progress.data.value, relaunchOn(h).progress.data.value)
    }

    @Test
    fun aRunThatGoesOnIsCreditedByItsOwnEndOnly() {
        val h = flying(SUNDAY)
        background(h)
        h.clock.day = MONDAY
        h.post(UiCommand.AppVisible(true))
        h.post(UiCommand.Resume)
        h.state.score = 30
        h.state.coins = 20
        h.sim.showGameOver()
        h.frame()
        val d = h.progress.data.value
        assertEquals(7, d.runs)
        assertEquals(30, d.best)
        assertEquals(20, d.stats.coinsTotal)
        assertNull(d.pendingRun)
        assertNull(d.pendingRunWeek)
        assertEquals(30, h.ui.league?.playerScore)
        assertNull(h.ui.league?.pendingReward)
        val again = relaunchOn(h).progress.data.value
        assertEquals(7, again.runs)
        assertEquals(d.coins, again.coins)
    }

    @Test
    fun leavingAResumedRunLeavesNothingPendingForTheNextOne() {
        val h = flying()
        background(h)
        h.post(UiCommand.AppVisible(true))
        h.post(UiCommand.GoToMenu)
        assertNull(h.progress.data.value.pendingRun)
        h.post(UiCommand.Play)
        background(h) // the new run still hovers
        assertNull(h.progress.data.value.pendingRun)
        assertEquals(7, relaunchOn(h).progress.data.value.runs)
    }

    @Test
    fun aFinishedRunIsNotStoredAgain() {
        val h = flying()
        h.sim.showGameOver()
        h.frame()
        h.post(UiCommand.RequestRewardedAd(RewardKind.DoubleCoins))
        val before = h.progress.data.value
        background(h) // the x2 ad covers the game over
        assertEquals(before, h.progress.data.value)
        h.post(UiCommand.AppVisible(true))
        h.post(UiCommand.RewardResult(RewardKind.DoubleCoins, true))
        background(h)
        val d = h.progress.data.value
        assertEquals(before.coins + 12, d.coins)
        val again = relaunchOn(h).progress.data.value
        assertEquals(d.runs, again.runs)
        assertEquals(d.coins, again.coins)
    }

    @Test
    fun menuHoverAndTutorialStoreNoRun() {
        val h = LoopHarness()
        background(h)
        assertNull(h.progress.data.value.pendingRun)
        h.post(UiCommand.AppVisible(true))
        h.post(UiCommand.Play)
        background(h)
        assertNull(h.progress.data.value.pendingRun)

        val first = LoopHarness(progressJson = "{}")
        first.post(UiCommand.Touch(0.5f, 0.7f))
        first.frames(0.2)
        assertTrue(first.state.tutorialActive && first.state.runTime > 0)
        background(first)
        assertNull(first.progress.data.value.pendingRun)
    }

    private companion object {
        /** Last day of 2026-W01 and first day of 2026-W02. */
        val SUNDAY = LocalDay(2026, 1, 4)
        val MONDAY = LocalDay(2026, 1, 5)
    }
}
