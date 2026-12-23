package de.robinrehbein.birdy.game.sim

import de.robinrehbein.birdy.game.DeathCause
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GameSimulation
import de.robinrehbein.birdy.game.GapSpec
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.RevivePay
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.bot.BotSkill
import de.robinrehbein.birdy.game.bot.simulate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The shield (native addition): absorbs exactly one fatal hit. */
class ShieldTest {
    private val dt = 1.0 / 60
    private val open = GapSpec(5.0, 5.0)
    private val SimHarness.shielded get() = state.power(PowerType.Shield) > 0
    private val SimHarness.pops get() = eventsOf<GameEvent.ShieldPopped>().map { it.cause }

    /** A run past the hover with an empty track and no automatic spawning. */
    private fun emptyRun(h: SimHarness, shield: Boolean = true) {
        h.sim.resetGame()
        h.sim.flap()
        h.sim.clearTrack()
        h.sim.zoneMarks.clear()
        h.state.lastGateZ = -1000.0
        h.state.y = 5.0
        h.state.vy = 0.0
        if (shield) h.sim.activatePower(PowerType.Shield)
        h.events.clear()
    }

    /** Steps with the bird pinned at [y]. */
    private fun pinned(h: SimHarness, y: Double, seconds: Double, step: Double = dt, until: () -> Boolean = { false }) {
        var t = 0.0
        while (t < seconds) {
            h.state.y = y
            h.state.vy = 0.0
            h.sim.step(step, null)
            if (until()) return
            t += step
        }
    }

    @Test
    fun staysUntilUsedWithoutATimer() {
        val h = SimHarness()
        emptyRun(h)
        pinned(h, 5.0, 40.0) // the empty test track lasts about 45 s
        assertTrue(h.shielded)
        assertEquals(1.0, h.state.power(PowerType.Shield))
        assertFalse(h.state.invincible, "a shield is not invulnerability")
        assertTrue(h.eventsOf<GameEvent.PowerDown>().isEmpty())
    }

    @Test
    fun absorbsEveryDeathCauseOnce() {
        // Bird height that provokes each cause in a lane with the gap 2.5..7.5.
        val cases = listOf(
            Triple(DeathCause.Blocked, null, 5.0),
            Triple(DeathCause.PipeTop, open, 8.0),
            Triple(DeathCause.PipeBottom, open, 2.0),
            Triple(DeathCause.Plant, open.copy(plant = true), 2.95),
        )
        for ((cause, spec, y) in cases) {
            for (shield in listOf(true, false)) {
                val h = SimHarness()
                emptyRun(h, shield)
                if (cause == DeathCause.Plant) h.state.time = 2.95 * 60 / Tuning.FALLBACK_BPM - 0.2 // cactus fully up
                val gate = h.sim.debug.scriptedRow(-4.0, listOf(open, spec, open))
                pinned(h, y, 1.5)
                if (shield) {
                    assertEquals(GameMode.Playing, h.state.mode, "$cause survived")
                    assertEquals(listOf(cause), h.pops)
                    assertFalse(h.shielded)
                    assertTrue(gate.passed)
                    assertEquals(1, h.state.score, "the row still counts")
                    assertTrue(h.eventsOf<GameEvent.Buzz>().isNotEmpty())
                    assertTrue(h.eventsOf<GameEvent.Died>().isEmpty())
                } else {
                    assertEquals(cause, h.state.deathCause, "control: $cause kills without a shield")
                }
            }
        }
    }

    @Test
    fun groundHitBouncesLikeTheStar() {
        val h = SimHarness()
        emptyRun(h)
        h.state.y = 0.2
        h.state.vy = -10.0
        h.sim.step(dt, null)
        assertEquals(listOf(DeathCause.Ground), h.pops)
        assertEquals(Tuning.FLAP_VELOCITY * 0.9, h.state.vy)
        assertEquals(Tuning.SHIELD_GRACE, h.state.grace)
        assertEquals(GameMode.Playing, h.state.mode)
        // Without any input the bird comes down again after the grace and dies for real.
        h.run(5.0) { h.state.mode != GameMode.Playing }
        assertEquals(DeathCause.Ground, h.state.deathCause)
        assertEquals(1, h.pops.size)
    }

    @Test
    fun oneRowNeverHitsTwiceAtAnySpeedButTheNextRowDoes() {
        for (score in listOf(0, 20, 40, 1000)) for (step in listOf(1.0 / 30, 1.0 / 60, 1.0 / 144)) {
            val h = SimHarness()
            emptyRun(h)
            h.state.score = score
            h.state.speed = Difficulty.baseSpeed(score) // 18 .. 42
            val label = "speed ${h.state.speed}, dt $step"
            val first = h.sim.debug.scriptedRow(-6.0, listOf(null, null, null))
            val second = h.sim.debug.scriptedRow(-6.0 - Difficulty.spacing(score), listOf(null, null, null))
            pinned(h, 5.0, 3.0, step) { h.state.grace == 0.0 && h.pops.isNotEmpty() }
            assertEquals(GameMode.Playing, h.state.mode, label)
            assertTrue(first.z > 1.1 + 0.25 + h.state.radius, "$label: clear of the row, z ${first.z}")
            assertTrue(second.z < -(1.1 + 0.25 + h.state.radius), "$label: grace ends before the next row")
            pinned(h, 5.0, 3.0, step) { h.state.mode != GameMode.Playing }
            assertEquals(DeathCause.Blocked, h.state.deathCause, "$label: only one hit is absorbed")
            assertEquals(1, h.pops.size, label)
        }
    }

    @Test
    fun touchingTwoPipesOfARowInOneFrameIsOneHit() {
        val h = SimHarness()
        emptyRun(h)
        h.sim.debug.scriptedRow(-0.3, listOf(null, null, null))
        h.state.lane = 2
        h.state.x = 1.1 // mid-switch: both the middle and the right pipe are in reach
        h.sim.step(dt, null)
        assertEquals(1, h.pops.size)
        pinned(h, 5.0, 2.0)
        assertEquals(GameMode.Playing, h.state.mode)
    }

    @Test
    fun graceFarmsNoNearMissesAndEndsTheChain() {
        val h = SimHarness()
        emptyRun(h)
        h.state.nearChain = 4
        // Scrapes the lower pipe (a close call so far), then touches it.
        val gate = h.sim.debug.scriptedRow(-1.8, listOf(open, open, open))
        pinned(h, 3.0, 0.03)
        assertNotNull(gate.minClear)
        pinned(h, 2.5, 0.5) { gate.passed }
        assertEquals(listOf(DeathCause.PipeBottom), h.pops)
        assertEquals(0, h.state.nearChain)
        // A second row grazed while blinking.
        assertTrue(h.state.grace > 0)
        val next = h.sim.debug.scriptedRow(-3.0, listOf(open, open, open))
        pinned(h, 3.0, 0.5) { next.passed }
        assertTrue(next.passed && h.state.grace > 0)
        assertTrue(h.eventsOf<GameEvent.NearMiss>().isEmpty())
        assertEquals(0, h.state.coins)
    }

    @Test
    fun starAndItsGraceKeepTheShield() {
        val h = SimHarness()
        emptyRun(h)
        h.sim.activatePower(PowerType.Star)
        h.sim.debug.scriptedRow(-3.0, listOf(null, null, null))
        pinned(h, 5.0, 1.0)
        h.state.y = 0.2
        h.sim.step(dt, null)
        assertTrue(h.events.any { it is GameEvent.Bounce })
        assertTrue(h.shielded)
        pinned(h, 5.0, 10.0) { h.state.power(PowerType.Star) == 0.0 }
        assertTrue(h.state.grace > 0)
        h.sim.debug.scriptedRow(-3.0, listOf(null, null, null))
        pinned(h, 5.0, 0.4)
        assertTrue(h.shielded, "the star's grace doesn't use it up either")
        assertTrue(h.pops.isEmpty())
        // Afterwards it still works.
        pinned(h, 5.0, 2.0) { h.state.grace == 0.0 }
        h.sim.debug.scriptedRow(-3.0, listOf(null, null, null))
        pinned(h, 5.0, 0.5)
        assertEquals(listOf(DeathCause.Blocked), h.pops)
        assertEquals(GameMode.Playing, h.state.mode)
    }

    @Test
    fun collectingASecondOnePaysCoins() {
        val h = SimHarness()
        emptyRun(h, shield = false)
        repeat(2) { n ->
            val p = h.sim.pickups.first { it.type == PowerType.Shield }
            p.active = true; p.x = 0.0; p.y = 5.0; p.z = -0.5
            pinned(h, 5.0, dt)
            assertFalse(p.active)
            assertTrue(h.shielded)
            assertEquals(n * Tuning.SHIELD_BONUS, h.state.coins)
            assertEquals(n + 1, h.state.run.powerups, "both count for missions")
        }
        assertEquals(listOf("shieldBonus"), h.eventsOf<GameEvent.Toast>().map { it.key })
        // Not stacked: one hit uses it up.
        h.sim.debug.scriptedRow(-3.0, listOf(null, null, null))
        pinned(h, 5.0, 0.5)
        assertFalse(h.shielded)
    }

    @Test
    fun newRunAndMenuResetIt() {
        val h = SimHarness()
        emptyRun(h)
        h.sim.resetGame()
        assertFalse(h.shielded)
        h.sim.activatePower(PowerType.Shield)
        h.sim.goToMenu()
        assertFalse(h.shielded)
        h.sim.resetGame()
        assertFalse(h.shielded)
        assertEquals(0.0, h.state.grace)
    }

    @Test
    fun absorbedHitOffersNoReviveAndReviveStartsWithoutShield() {
        val h = SimHarness(progress = FakeProgress(best = 10))
        h.sim.reviveOption = { RevivePay.Coins }
        emptyRun(h)
        h.state.score = 9
        h.sim.debug.scriptedRow(-3.0, listOf(null, null, null))
        pinned(h, 5.0, 2.0)
        assertEquals(1, h.pops.size)
        assertTrue(h.sim.reviveEligible(), "control: a crash now would offer one")
        assertNull(h.state.revive)
        assertFalse(h.state.reviveOffered)
        assertNull(h.state.lastRun)
        // A real crash later, touching a shield pickup in the very same frame.
        h.sim.debug.scriptedRow(-1.5, listOf(null, null, null))
        val p = h.sim.pickups.first { it.type == PowerType.Shield }
        p.active = true; p.x = 0.0; p.y = 5.0; p.z = 0.0
        pinned(h, 5.0, dt)
        assertEquals(GameMode.Dead, h.state.mode)
        h.run(3.0) { h.state.revive != null }
        assertNotNull(h.sim.acceptRevive())
        h.sim.reviveResult(true)
        assertEquals(GameMode.Playing, h.state.mode)
        assertFalse(h.shielded)
        assertEquals(Tuning.REVIVE_GRACE, h.state.grace)
        // A shield collected after the revive works as usual.
        h.sim.flap()
        h.state.grace = 0.0
        h.sim.activatePower(PowerType.Shield)
        h.sim.debug.scriptedRow(-3.0, listOf(null, null, null))
        pinned(h, 5.0, 0.5)
        assertEquals(2, h.pops.size)
        assertEquals(GameMode.Playing, h.state.mode)
    }

    @Test
    fun isInThePickupPool() {
        val h = SimHarness(seed = 3)
        assertEquals(PowerType.entries.size * Tuning.PICKUPS_PER_TYPE, h.sim.pickups.size)
        emptyRun(h)
        val drawn = HashSet<PowerType>()
        repeat(200) {
            for (p in h.sim.pickups) p.active = false
            h.sim.placePickup(0.0, 5.0, -50.0)
            drawn += h.sim.pickups.first { it.active }.type
        }
        assertEquals(PowerType.entries.toSet(), drawn)
    }

    @Test
    fun runsWithShieldsAreDeterministic() {
        fun play(): Pair<List<GameEvent>, Any> {
            val events = ArrayList<GameEvent>()
            val sim = GameSimulation(FakeProgress(), Random(77)) { events += it }
            return events to simulate(sim, 15, BotSkill.GOOD, 60.0)
        }
        val a = play()
        val b = play()
        assertTrue(a.first.any { it is GameEvent.ShieldPopped }, "the seed uses shields in real play")
        assertEquals(a.second, b.second)
        assertEquals(a.first, b.first)
    }
}
