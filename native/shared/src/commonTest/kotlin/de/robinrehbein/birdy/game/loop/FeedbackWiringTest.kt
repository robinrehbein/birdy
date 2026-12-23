package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.audio.Sfx
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GapSpec
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.meta.Achievements
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the player hears, feels and reads at the moments a run changes. */
class FeedbackWiringTest {
    /** Everything is unlocked already: an achievement's toast and pulse would mix in. */
    private val achieved = Achievements.ALL.joinToString(",") { "\"${it.id}\"" }
    private val h = LoopHarness("""{"coins":500,"best":20,"runs":6,"tutorialDone":true,"achieved":[$achieved]}""")

    /** Flies level through one row with a gap of [size], after [chain] near misses in a row. */
    private fun passRow(size: Double, chain: Int) {
        h.sim.clearTrack()
        h.state.nearChain = chain
        h.sim.debug.scriptedRow(-2.0, List(3) { GapSpec(5.0, size) }, h.sim.gates[5])
        val score = h.state.score
        h.haptics.calls.clear()
        h.audio.sfxLog.clear()
        h.audio.log.clear()
        while (h.state.score == score) {
            h.state.y = 5.0
            h.state.vy = 0.0
            h.frame()
            check(h.state.mode == GameMode.Playing)
        }
    }

    @Test
    fun feverStartIsFeltAsTheStrongPulse() {
        h.startRun(god = false)
        passRow(TIGHT, chain = 2)
        assertTrue(h.state.feverActive)
        assertEquals(listOf(24), h.haptics.calls, "the near miss's weak pulse must not cut it off")
        passRow(TIGHT, chain = 3)
        assertEquals(listOf(15), h.haptics.calls)
    }

    @Test
    fun feverEndIsHeardAndReadOnce() {
        h.startRun(god = false)
        passRow(WIDE, chain = 4)
        assertFalse(h.state.feverActive)
        assertEquals("feverEnd", h.ui.popup?.text)
        assertEquals(1, h.audio.sfxLog.count { it == Sfx.PowerDown })
        assertEquals("hype:false", h.audio.log.last { it.startsWith("hype:") })
        h.frames(1.0 / 60)
        passRow(WIDE, chain = 0)
        assertEquals(0, h.audio.sfxLog.count { it == Sfx.PowerDown })
    }

    @Test
    fun aShortComboEndsQuietly() {
        h.startRun(god = false)
        passRow(WIDE, chain = 2)
        assertNull(h.ui.popup)
        assertFalse(Sfx.PowerDown in h.audio.sfxLog)
    }

    @Test
    fun feverEndingUnderTheStarDoesNotSoundLikeTheStarRanOut() {
        h.startRun(god = false)
        h.sim.debug.activatePower(PowerType.Star)
        passRow(WIDE, chain = 4)
        assertEquals("feverEnd", h.ui.popup?.text)
        assertFalse(Sfx.PowerDown in h.audio.sfxLog)
        assertEquals("hype:true", h.audio.log.last { it.startsWith("hype:") })
    }

    @Test
    fun mutedGameStaysStill() {
        h.game.audio.setMuted(true)
        h.haptics.calls.clear()
        h.game.game.inject(GameEvent.Buzz(70))
        assertTrue(h.haptics.calls.isEmpty())
        h.game.audio.setMuted(false)
        h.frame()
        assertTrue(h.haptics.calls.isEmpty(), "nothing is kept for later")
    }

    private companion object {
        /** Clearance 0.3, below the near-miss limit of 0.45. */
        const val TIGHT = 1.4
        const val WIDE = 5.0
    }
}
