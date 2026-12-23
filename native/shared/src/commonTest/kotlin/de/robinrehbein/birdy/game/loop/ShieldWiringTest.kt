package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.audio.Sfx
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.view.bird.BirdView
import de.robinrehbein.birdy.view.fx.FxView
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The shield through the whole loop: HUD chip, bubble, sound, haptics. The harness save predates it. */
class ShieldWiringTest {
    private val bird = BirdView()
    private val fx = FxView(bird, Random(1))
    private val h = LoopHarness(views = GameViews(bird = bird, fx = fx))
    private val i = PowerType.Shield.ordinal

    @Test
    fun chipAndBubbleShowUntilThePop() {
        h.startRun(god = false)
        assertEquals(1.0, h.sim.powerDuration(PowerType.Shield))
        h.sim.debug.activatePower(PowerType.Shield)
        h.frame()
        assertTrue(h.ui.powerActive[i])
        assertFalse(h.ui.powerEnding[i], "an untimed chip never blinks")
        assertEquals(1f, h.ui.power[i])
        assertTrue(fx.shield.group.visible)

        h.haptics.calls.clear()
        h.state.y = 0.2
        h.state.vy = -10.0
        h.frame()
        assertEquals(GameMode.Playing, h.state.mode)
        assertTrue(Sfx.ShieldPop in h.audio.sfxLog)
        assertFalse(Sfx.Hit in h.audio.sfxLog)
        assertEquals(listOf(45), h.haptics.calls)
        assertFalse(h.ui.powerActive[i])
        assertNotNull(h.ui.popup)
        assertTrue(fx.shield.group.visible, "the bubble bursts")
        // The bubble fades out (after the short freeze-frame) while the bird still flies.
        h.sim.debug.setGod(true)
        h.frames(0.5)
        assertFalse(fx.shield.group.visible)
        assertEquals(GameMode.Playing, h.state.mode)
    }
}
