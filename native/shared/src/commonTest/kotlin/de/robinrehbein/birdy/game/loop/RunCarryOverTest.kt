package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.meta.WorldItem
import de.robinrehbein.birdy.platform.Ads
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.RewardKind
import de.robinrehbein.birdy.view.world.WorldView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regressions: nothing of a gesture, run, shop visit or game over may carry over into the next one. */
class RunCarryOverTest {
    private class AllAds : Ads {
        override val status: StateFlow<AdsStatus> =
            MutableStateFlow(AdsStatus(supported = true, ready = RewardKind.entries.toSet()))
        override fun init() = Unit
        override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) = Unit
        override fun showInterstitial(onResult: (shown: Boolean) -> Unit) = Unit
        override fun showPrivacyOptions() = Unit
    }

    private fun crash(h: LoopHarness) {
        h.sim.clearTrack()
        h.state.lastGateZ = -1000.0
        h.state.y = 5.0
        h.sim.debug.scriptedRow(-0.5, listOf(null, null, null))
        var frames = 0
        while (h.state.mode == GameMode.Playing && frames++ < 30) h.frame()
        assertEquals(GameMode.Dead, h.state.mode)
    }

    @Test
    fun swipeThatStartedTheRunDoesNotSwitchLanesOnALaterFirstTap() {
        val h = LoopHarness()
        // One sloppy sideways gesture on the free area of the start menu starts the run (hovering).
        h.post(UiCommand.Touch(0.3f, 0.3f))
        h.post(UiCommand.TouchMove(0.6f, 0.3f))
        h.post(UiCommand.TouchUp)
        assertTrue(h.state.hold)
        h.frames(2.0)
        h.post(UiCommand.Touch(0.5f, 0.5f))
        h.post(UiCommand.TouchUp)
        h.frames(0.1)
        assertFalse(h.state.hold)
        assertEquals(1, h.state.lane, "a swipe older than SWIPE_BUFFER_TIME must be forgotten")
    }

    @Test
    fun zoneBannerOfTheLastRunIsGoneInTheNextRun() {
        val h = LoopHarness()
        h.startRun()
        h.game.game.inject(GameEvent.ZoneEntered(1))
        h.frame()
        assertNotNull(h.ui.zoneBanner)
        h.sim.showGameOver()
        h.frames(0.5)
        h.post(UiCommand.Restart)
        assertEquals(GameMode.Playing, h.state.mode)
        assertNull(h.ui.zoneBanner, "the new run starts in zone 1 without the old zone's banner")
    }

    @Test
    fun sceneryOfAZoneNeverReachedDoesNotStayForTheNextRun() {
        val world = WorldView(Random(3))
        val h = LoopHarness(views = GameViews(world = world))
        val home = (h.progress.equipped(Kind.World) as WorldItem).scenery
        h.startRun()
        // The first rush is spawned far ahead: the scenery switches long before the zone is entered.
        h.game.game.inject(GameEvent.SceneryTheme(1))
        assertTrue(world.scenery.theme != home)
        h.sim.showGameOver()
        h.frames(0.5)
        h.sim.debug.setGod(false)
        h.post(UiCommand.Restart)
        assertTrue(h.sim.zoneMarks.isEmpty(), "precondition: no rush spawned yet at the start of a run")
        assertEquals(home, world.scenery.theme)
    }

    @Test
    fun backDuringTheDeathFreezeStillSavesTheRun() {
        val h = LoopHarness()
        h.startRun(god = false)
        h.state.score = 25
        h.state.coins = 12
        crash(h)
        val wallet = h.progress.data.value.coins
        h.post(UiCommand.Back) // meant as "pause", a moment too late
        assertEquals(25, h.progress.data.value.best)
        assertTrue(h.progress.data.value.coins >= wallet + 12)
        assertEquals(7, h.progress.data.value.runs)
        h.frames(1.0)
        assertEquals(7, h.progress.data.value.runs, "saved once")
        h.post(UiCommand.Back)
        assertEquals(GameMode.Ready, h.state.mode)
    }

    private fun pipePreviewVisible(h: LoopHarness): Boolean =
        h.game.scene.children.first { it.position.x == -2.4f && it.position.z == 2.6f }.visible

    @Test
    fun bufferedSwipeStillWorksWithinItsWindow() {
        val h = LoopHarness()
        h.post(UiCommand.Play)
        h.sim.swipe(+1)
        h.frames(Tuning.SWIPE_BUFFER_TIME / 2)
        h.sim.flap()
        h.frame()
        assertEquals(2, h.state.lane)
    }
}
