package de.robinrehbein.birdy.game.sim

import de.robinrehbein.birdy.game.Formation
import de.robinrehbein.birdy.game.FormationRun
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GapSpec
import de.robinrehbein.birdy.game.GateRow
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.RevivePay
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.WorldConst
import de.robinrehbein.birdy.game.bot.Bot
import de.robinrehbein.birdy.game.bot.BotSkill
import de.robinrehbein.birdy.meta.Translations
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Formations (native addition): authored sequences of rows between the random ones. */
class FormationTest {
    private val eps = 1e-9
    private val scores = listOf(8, 12, 20, 30, 39, 40, 60, 100, 400, 2000)

    private fun open(row: List<GapSpec?>) = row.indices.filter { row[it] != null }

    private fun assertReachable(prev: List<GapSpec?>, row: List<GapSpec?>, score: Int, label: String) {
        val r = Reach.atScore(score)
        for (j in open(prev)) {
            assertTrue(open(row).any { r.reach(prev[j]!!.center, row[it]!!.center, abs(it - j)) }, "$label: lane $j of $prev -> $row")
        }
    }

    /** Every plan of [kind] over all speeds, start rows and random preceding rows. */
    private fun forEachPlan(kind: Formation, check: (FormationRun, prev: List<GapSpec?>?, score: Int, row: Int) -> Unit) {
        for (score in scores) for (seed in 0 until 150) {
            val rng = Random(seed * 31 + score)
            val row = 10 + rng.nextInt(20) * Tuning.ZONE_ROWS + rng.nextInt(Tuning.ZONE_ROWS - kind.rows + 1)
            val prev = if (row % Tuning.ZONE_ROWS == 0) null else RowGenerator.gateSpec(score, row - 1, null, false, rng).spec
            val run = Formations.plan(kind, score, row, prev, rng)
            if (prev == null) assertNotNull(run, "$kind always fits after a coin rush")
            if (run != null) check(run, prev, score, row)
        }
    }

    // --- layout ---------------------------------------------------------------------------------

    @Test
    fun everyFormationIsReachableAtEverySpeed() {
        for (kind in Formation.entries) {
            var checked = 0
            forEachPlan(kind, { run, prev, score, _ ->
                // Whatever the score has risen to when a row spawns.
                for (later in 0..Formations.PLAN_AHEAD) {
                    if (prev != null) assertReachable(prev, run.rows[0], score + later, "$kind entry at $score+$later")
                    for ((a, b) in run.rows.zipWithNext()) assertReachable(a, b, score + later, "$kind at $score+$later")
                }
                checked++
            })
            assertTrue(checked > 300, "$kind planned only $checked times")
        }
    }

    @Test
    fun rowsStayInBoundsAndAlwaysHaveAPlainOpenLane() {
        for (kind in Formation.entries) forEachPlan(kind) { run, _, score, row ->
            assertEquals(kind.rows, run.rows.size)
            assertEquals(kind.rows, run.line.size)
            run.rows.forEachIndexed { i, spec ->
                assertEquals(3, spec.size)
                assertNotNull(spec[run.line[i]], "the coin line leads through an open lane")
                for (g in spec.filterNotNull()) {
                    assertTrue(g.size >= Difficulty.MIN_GAP - eps, "$kind gap ${g.size}")
                    assertTrue(g.size <= RowGenerator.gapSize(Difficulty.intensity(score, row + i)) + eps, "never wider than random rows")
                    assertTrue(g.center >= RowGenerator.bandLow(g.size) - eps && g.center <= RowGenerator.bandHigh(g.size) + eps, "$kind $g")
                    assertEquals(GapSpec(g.center, g.size), g, "no obstacle in a formation gap")
                }
            }
            for ((a, b) in run.line.zipWithNext()) assertTrue(abs(a - b) <= 1, "$kind line ${run.line}")
        }
    }

    @Test
    fun shapesAreRecognisable() {
        for (kind in Formation.entries) forEachPlan(kind) { run, _, _, _ ->
            val lanes = run.rows.map { open(it) }
            val y = run.rows.mapIndexed { i, r -> r[run.line[i]]!!.center }
            val dy = y.zipWithNext { a, b -> b - a }
            when (kind) {
                Formation.Staircase -> {
                    assertTrue(lanes == listOf(listOf(0), listOf(1), listOf(2)) || lanes == listOf(listOf(2), listOf(1), listOf(0)))
                    assertTrue(dy.all { it > 1.0 } || dy.all { it < -1.0 }, "steps $dy")
                }
                Formation.Slalom -> {
                    assertTrue(lanes.all { it.size == 1 })
                    assertTrue(lanes.zipWithNext().all { (a, b) -> a != b } && lanes[0] == lanes[2] && lanes[1] == lanes[3])
                    assertTrue(dy.all { abs(it) < eps })
                }
                Formation.Tunnel -> {
                    assertEquals(1, lanes.toSet().size)
                    assertEquals(1, lanes[0].size)
                    assertTrue(dy.all { abs(it) < eps })
                }
                Formation.Wave -> {
                    assertEquals(1, lanes.toSet().size)
                    assertTrue(dy.all { abs(it) > 1.0 } && dy.zipWithNext().all { (a, b) -> a * b < 0 }, "swing $dy")
                }
                Formation.Funnel -> {
                    assertEquals(listOf(3, 2, 1), lanes.map { it.size })
                    assertTrue(dy.all { abs(it) < eps })
                }
            }
        }
    }

    @Test
    fun tightnessGrowsWithTheScore() {
        fun size(kind: Formation, score: Int) = Formations.plan(kind, score, 15, null, Random(1))!!.rows[0].firstNotNullOf { it }.size
        for (kind in Formation.entries) assertTrue(size(kind, 10) > size(kind, 40), "$kind")
        assertTrue(Formations.chance(40) > Formations.chance(8))
        assertEquals(1, Formations.maxPerZone(20))
        assertEquals(2, Formations.maxPerZone(40))
    }

    // --- placement in a run -----------------------------------------------------------------------

    private class Spawned(val row: Int, val score: Int, val run: FormationRun?, val step: Int, val centers: List<Double?>)

    /** God-mode run; every row as it spawns. */
    private fun track(seed: Int, seconds: Double = 100.0): List<Spawned> {
        val h = SimHarness(seed = seed)
        h.sim.debug.setGod(true)
        h.sim.resetGame()
        h.sim.flap()
        val rows = ArrayList<Spawned>()
        var known = h.state.gatesSpawned
        assertTrue(h.sim.gates.none { it.formation != null }, "nothing in the pre-spawned rows")
        h.run(seconds) {
            if (h.state.gatesSpawned > known) {
                assertEquals(known + 1, h.state.gatesSpawned)
                val g = h.sim.gates.filter { it.active }.minBy { it.z }
                rows += Spawned(known, h.state.score, g.formation, g.formationStep, g.lanes.map { if (it.blocked) null else it.center })
                known++
            }
            assertTrue(h.sim.coins.any { !it.active }, "coin pool exhausted")
            h.pilot()
            false
        }
        return rows
    }

    @Test
    fun formationsKeepToTheirZoneAndTheirPace() {
        val kinds = HashSet<Formation>()
        var formationRows = 0
        var all = 0
        for (seed in 0 until 40) {
            val rows = track(seed)
            val runs = rows.filter { it.run != null }.groupBy { it.run!! }
            for ((run, r) in runs) {
                kinds += run.kind
                if (r.last().row == rows.last().row) continue // still spawning at the end
                assertEquals(run.rows.indices.toList(), r.map { it.step }, "complete and in order")
                assertEquals((r[0].row until r[0].row + run.rows.size).toList(), r.map { it.row }, "consecutive rows")
                assertEquals(1, r.map { it.row / Tuning.ZONE_ROWS }.toSet().size, "${run.kind} crosses a coin rush: ${r.map { it.row }}")
                assertTrue(r[0].score >= Formations.MIN_SCORE && r[0].row >= Tuning.WARMUP_GATES)
                // The fairness pass had nothing to correct.
                for (s in r) assertEquals(run.rows[s.step].map { it?.center }, s.centers)
            }
            for ((_, inZone) in runs.values.groupBy { it[0].row / Tuning.ZONE_ROWS }) assertTrue(inZone.size <= 2)
            for ((a, b) in runs.values.zipWithNext()) {
                assertTrue(b[0].row - a.last().row > Formations.MIN_BREAK, "random rows in between")
                assertTrue(a[0].run!!.kind != b[0].run!!.kind, "never the same shape twice in a row")
            }
            formationRows += rows.count { it.run != null }
            all += rows.count { it.score >= Formations.MIN_SCORE }
        }
        assertEquals(Formation.entries.toSet(), kinds)
        val share = formationRows.toDouble() / all
        println("formation rows: $formationRows of $all")
        assertTrue(share in 0.1..0.5, "mixed into the random rows: $share")
    }

    @Test
    fun deterministicForASeed() {
        fun key(seed: Int) = track(seed, 60.0).map { Triple(it.row, it.run?.kind, it.centers) }
        assertEquals(key(5), key(5))
    }

    @Test
    fun neverEarlyInTheTutorialOrTooCloseToTheRush() {
        val h = SimHarness()
        h.sim.startTutorialRun()
        h.state.score = 50
        h.state.gatesSpawned = 12
        repeat(200) { assertNull(h.sim.nextFormationRow()) }

        val rng = Random(1)
        repeat(300) {
            assertNull(Formations.maybeStart(FormationTrack(), Formations.MIN_SCORE - 1, 12, null, rng), "score too low")
            assertNull(Formations.maybeStart(FormationTrack(), 50, Tuning.WARMUP_GATES - 1, null, rng), "warm-up")
            for (row in 18..19) assertNull(Formations.maybeStart(FormationTrack(), 50, row, null, rng), "row $row")
            val short = Formations.maybeStart(FormationTrack(), 50, 17, null, rng)
            assertTrue(short == null || short.rows.size == 3)
        }
    }

    // --- flying one ---------------------------------------------------------------------------------

    private val SimHarness.bonuses get() = eventsOf<GameEvent.Toast>().filter { it.key.startsWith("formation") }

    /** A run at [score] whose next rows are [kind]. */
    private fun start(kind: Formation, score: Int = 12, seed: Int = 1, progress: FakeProgress = FakeProgress()): Pair<SimHarness, FormationRun> {
        val h = SimHarness(seed, progress)
        h.sim.resetGame()
        h.sim.flap()
        h.state.score = score
        h.state.speed = Difficulty.baseSpeed(score)
        assertTrue(h.sim.debug.startFormation(kind))
        h.events.clear()
        val run = h.sim.gates.first { it.formation != null }.formation!!
        assertEquals(kind, run.kind)
        return h to run
    }

    private fun rows(h: SimHarness, run: FormationRun) = h.sim.gates.filter { it.formation === run }.sortedBy { it.formationStep }

    /** The row to line up with: the bird leaves a passed row's pipes before it moves on. */
    private fun nextRow(h: SimHarness): GateRow? = h.sim.gates.filter { it.active && it.visible && it.z < 2.5 }.maxByOrNull { it.z }

    /** Steps with the bird held in the middle ([dy] off) of the coin line until [until] or the last row is passed. */
    private fun follow(h: SimHarness, run: FormationRun, dy: Double = 0.0, until: () -> Boolean = { false }) {
        val last = rows(h, run).last()
        var t = 0.0
        while (t < 20 && !(last.passed || last.formation !== run) && h.state.mode == GameMode.Playing) {
            val g = nextRow(h)!!
            val lane = if (g.formation === run) run.line[g.formationStep] else g.lanes.indexOfFirst { !it.blocked }
            h.state.lane = lane
            h.state.x = WorldConst.LANES[lane]
            h.state.y = g.lanes[lane].center + dy
            h.state.vy = 0.0
            h.sim.step(1.0 / 60, null)
            if (until()) return
            t += 1.0 / 60
        }
    }

    @Test
    fun aNearPerfectPlayerClearsEveryFormationAtEverySpeed() {
        for (kind in Formation.entries) for (score in scores) for (seed in 1..12) {
            val (h, run) = start(kind, score, seed)
            val bot = Bot(BotSkill.PRO, hop = Tuning.SWITCH_HOP, rng = Random(seed))
            val last = rows(h, run).last()
            h.run(15.0) {
                bot.decide(1.0 / 60, h.state, h.sim.gates)?.let { h.sim.tap(it) }
                last.passed || h.state.mode != GameMode.Playing
            }
            val label = "$kind at $score, seed $seed: ${h.state.deathCause}"
            assertTrue(last.passed, label)
            if (h.eventsOf<GameEvent.PowerUp>().none { it.type == PowerType.Star }) assertEquals(1, h.bonuses.size, label)
        }
    }

    @Test
    fun cleanFlightPaysOnceWithAToast() {
        for (kind in Formation.entries) {
            val (h, run) = start(kind)
            val before = h.state.score
            follow(h, run)
            assertEquals(before + kind.rows, h.state.score)
            assertEquals(listOf(kind.textKey), h.bonuses.map { it.key })
            assertEquals(mapOf<String, Any?>("n" to Tuning.FORMATION_BONUS), h.bonuses[0].params)
            // The line was collected on the way, the bonus came on top.
            val line = kind.rows - 1
            // (The test bird jumps to the next gap at once, so it can miss coins of a slanted line.)
            if (kind == Formation.Tunnel || kind == Formation.Funnel) assertEquals(line + Tuning.FORMATION_BONUS, h.state.coins, "$kind")
            assertTrue(h.state.coins in Tuning.FORMATION_BONUS..line + Tuning.FORMATION_BONUS, "$kind ${h.state.coins}")
            assertEquals(h.state.coins, h.eventsOf<GameEvent.CoinCollected>().sumOf { it.amount })
            h.run(0.5)
            assertEquals(1, h.bonuses.size)
            assertTrue(kind.textKey in Translations.TABLE)
        }
        val most = Tuning.FORMATION_BONUS + Formation.entries.maxOf { it.rows } - 1
        assertTrue(Tuning.FORMATION_BONUS >= 3 && most <= 8, "at most $most coins for line and bonus")
    }

    @Test
    fun oneCoinPerStepShowsTheLine() {
        for (kind in Formation.entries) for (seed in 1..10) {
            val (h, run) = start(kind, seed = seed)
            val rows = rows(h, run)
            val coins = h.sim.coins.filter { it.active }
            assertTrue(coins.none { it.z > rows[0].z }, "none on the way in")
            for ((i, pair) in rows.zipWithNext().withIndex()) {
                val (a, b) = pair
                val lane = run.line[i + 1]
                val c = coins.single { it.z < a.z && it.z >= b.z }
                assertEquals(WorldConst.LANES[lane], c.x, "$kind step $i: in the lane to take next")
                assertTrue(c.y > b.lanes[lane].gapLow && c.y < b.lanes[lane].gapHigh, "$kind step $i: at the height of its gap")
                assertTrue(c.z < (a.z + b.z) / 2, "$kind step $i: nearer to the row it announces")
            }
        }
    }

    @Test
    fun nearMissesStillCountInside() {
        val (h, run) = start(Formation.Tunnel)
        val size = run.rows[0][run.line[0]]!!.size
        follow(h, run, dy = -(size / 2 - Tuning.BIRD_RADIUS * 0.8 - 0.2))
        assertEquals(listOf(1, 2, 3, 4), h.eventsOf<GameEvent.NearMiss>().map { it.chain })
        assertEquals(1, h.bonuses.size)
    }

    @Test
    fun noBonusWithTheStar() {
        for (step in 0 until Formation.Slalom.rows) {
            val (h, run) = start(Formation.Slalom)
            val row = rows(h, run)[step]
            // Star (then only its grace) while level with a single row.
            follow(h, run) {
                h.state.power[PowerType.Star.ordinal] = if (abs(row.z) < 1) 1.0 else 0.0
                false
            }
            assertTrue(rows(h, run).last().passed)
            assertTrue(h.bonuses.isEmpty(), "star at step $step")
        }
    }

    @Test
    fun aHeldShieldIsFineAPoppedOneIsNot() {
        val (held, run) = start(Formation.Staircase)
        held.sim.activatePower(PowerType.Shield)
        follow(held, run)
        assertEquals(1, held.bonuses.size)

        // Popped by the ground between two rows, with the grace over before the next one.
        val (h, r) = start(Formation.Staircase)
        h.sim.activatePower(PowerType.Shield)
        follow(h, r) { rows(h, r)[0].passed }
        assertTrue(h.sim.absorbHit(de.robinrehbein.birdy.game.DeathCause.Ground))
        h.state.grace = 0.0
        follow(h, r)
        assertTrue(rows(h, r).last().passed)
        assertTrue(h.bonuses.isEmpty())

        // Popped before the formation: a clean flight still counts.
        val (b, rb) = start(Formation.Staircase)
        b.sim.activatePower(PowerType.Shield)
        assertTrue(b.sim.absorbHit(de.robinrehbein.birdy.game.DeathCause.Ground))
        follow(b, rb)
        assertEquals(1, b.bonuses.size)
    }

    @Test
    fun crashAndReviveForfeitTheBonusButNotTheNextOne() {
        for (step in 0 until Formation.Wave.rows) {
            val (h, run) = start(Formation.Wave, score = 20, progress = FakeProgress(best = 25))
            h.sim.reviveOption = { RevivePay.Ad }
            val row = rows(h, run)[step]
            follow(h, run) { row.z > -1.0 }
            h.state.y = 13.5
            h.sim.step(1.0 / 60, null)
            assertEquals(GameMode.Dead, h.state.mode)
            h.run(3.0) { h.state.revive != null }
            assertEquals(RevivePay.Ad, h.sim.acceptRevive())
            h.sim.reviveResult(true)
            h.sim.flap()
            h.state.grace = 0.3 // clear of the row that was hit, but over before the next one
            follow(h, run)
            assertEquals(GameMode.Playing, h.state.mode)
            assertTrue(h.bonuses.isEmpty(), "crash at step $step")

            assertTrue(h.sim.debug.startFormation(Formation.Funnel))
            h.state.grace = 0.0
            val next = h.sim.gates.first { it.formation?.kind == Formation.Funnel }.formation!!
            follow(h, next)
            assertEquals(listOf("formationFunnel"), h.bonuses.map { it.key }, "after a crash at step $step")
        }
    }

    @Test
    fun recordMarkerAndPooledRowsKeepWorking() {
        val (h, run) = start(Formation.Slalom, progress = FakeProgress(best = 11))
        assertEquals(listOf(false, true, false, false), rows(h, run).map { it.record })
        val row = rows(h, run)[0]
        assertSame(run, row.formation)
        GateRows.configure(row, -50.0, listOf(GapSpec(5.0, 4.0), null, null), -1)
        assertNull(row.formation, "a reused row leaves its formation")

        // A new run starts without leftovers of a half-spawned formation.
        h.sim.formations.spawning = run
        h.sim.formations.flying = run
        h.sim.resetGame()
        assertNull(h.sim.formations.spawning)
        assertNull(h.sim.formations.flying)
        assertTrue(h.sim.gates.none { it.active && it.formation != null })
    }

    @Test
    fun aDuePowerUpWaitsForTheNextRandomRow() {
        val (h, run) = start(Formation.Tunnel)
        h.sim.clearTrack()
        h.sim.formations.spawning = FormationRun(run.kind, run.rows, run.line)
        h.state.prevGaps = null
        h.state.gatesSpawned = 10
        h.state.gatesToPower = 1
        repeat(run.rows.size) { h.sim.spawnGate(-60.0 - 40 * it) }
        assertTrue(h.sim.pickups.none { it.active })
        assertTrue(h.state.gatesToPower <= 0)
        assertFalse(h.sim.formations.spawning != null)
        var more = 0
        while (h.sim.pickups.none { it.active } && more < 5) h.sim.spawnGate(-300.0 - 40 * more++)
        assertTrue(h.sim.pickups.any { it.active }, "placed after the formation")
    }
}
