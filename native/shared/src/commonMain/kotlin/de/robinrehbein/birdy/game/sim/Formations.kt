package de.robinrehbein.birdy.game.sim

import de.robinrehbein.birdy.game.Formation
import de.robinrehbein.birdy.game.FormationRun
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GameSimulation
import de.robinrehbein.birdy.game.GapSpec
import de.robinrehbein.birdy.game.GateRow
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.WorldConst
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Set-piece bookkeeping of a run (native addition); cleared with the track. */
class FormationTrack {
    /** Being spawned: its remaining rows come next. */
    var spawning: FormationRun? = null
    /** Being flown: set at its first row, null again after its last one. */
    var flying: FormationRun? = null
    /** The previous kind, so the same shape never comes twice in a row. */
    var last: Formation? = null
    /** Earliest row index for the next one (random rows in between). */
    var notBefore = 0
    var zone = -1
    var inZone = 0

    fun reset() {
        spawning = null
        flying = null
        last = null
        notBefore = 0
        zone = -1
        inZone = 0
    }
}

/**
 * Formations (native addition, main-a.md §8.1b): 3-4 consecutive rows with an authored shape.
 * A whole formation is planned before its first row spawns, against a stricter budget than the
 * random rows get, so `makeReachable` never has to bend it out of shape.
 */
object Formations {
    /** Score from which formations appear. */
    const val MIN_SCORE = 8
    /** Random rows between two formations. */
    const val MIN_BREAK = 2
    /** Planning uses the reach this many points later: covers the score rising while it is flown. */
    const val PLAN_AHEAD = 10
    /** Share of the reach budgets a plan may use (like the pull-in of [makeReachable]). */
    const val MARGIN = 0.9

    /**
     * How much narrower the gaps are than in a random row (never below [Difficulty.MIN_GAP]): the
     * tunnel is about precision, and the two level shapes would otherwise be a breather.
     */
    fun squeeze(kind: Formation): Double = when (kind) {
        Formation.Tunnel -> 0.5
        Formation.Slalom, Formation.Funnel -> 0.3
        Formation.Staircase, Formation.Wave -> 0.0
    }

    /** Chance per possible start row. */
    fun chance(score: Int): Double = 0.12 + 0.12 * Difficulty.difficulty(score)

    fun maxPerZone(score: Int): Int = if (Difficulty.difficulty(score) < 1) 1 else 2

    /** One row of a shape: open lanes and height relative to the first row. */
    private class Step(val open: List<Int>, val dy: Double)

    /** A concrete shape: its rows and the lane of the guiding coin line per row. */
    private class Shape(val steps: List<Step>, val line: List<Int>) {
        constructor(lanes: List<Int>, dy: (Int) -> Double) : this(lanes.mapIndexed { i, l -> Step(listOf(l), dy(i)) }, lanes)
    }

    /** Rolls whether a formation starts with row [gatesSpawned]; draws from [rng] only if one could. */
    fun maybeStart(track: FormationTrack, score: Int, gatesSpawned: Int, prev: List<GapSpec?>?, rng: Random): FormationRun? {
        val zone = gatesSpawned / Tuning.ZONE_ROWS
        if (zone != track.zone) {
            track.zone = zone
            track.inZone = 0
        }
        if (score < MIN_SCORE || gatesSpawned < Tuning.WARMUP_GATES || gatesSpawned < track.notBefore) return null
        if (track.inZone >= maxPerZone(score)) return null
        val left = Tuning.ZONE_ROWS - gatesSpawned % Tuning.ZONE_ROWS
        val kinds = Formation.entries.filter { it.rows <= left && it != track.last }
        if (kinds.isEmpty() || rng.nextDouble() >= chance(score)) return null
        val run = plan(kinds[floor(rng.nextDouble() * kinds.size).toInt()], score, gatesSpawned, prev, rng) ?: return null
        track.last = run.kind
        track.inZone++
        track.notBefore = gatesSpawned + run.rows.size + MIN_BREAK
        return run
    }

    /**
     * Lays [kind] out from row [gatesSpawned] on: the first mirrored variant (random order) whose
     * first row is within reach of every open gap of [prev]; null if there is none.
     */
    fun plan(kind: Formation, score: Int, gatesSpawned: Int, prev: List<GapSpec?>?, rng: Random): FormationRun? {
        val d = min(1.0, Difficulty.intensity(score, gatesSpawned))
        val reach = Reach.atScore(score + PLAN_AHEAD)
        val sizes = List(kind.rows) {
            max(Difficulty.MIN_GAP, RowGenerator.gapSize(Difficulty.intensity(score, gatesSpawned + it)) - squeeze(kind))
        }
        // One band for all rows: the widest gap has the narrowest one.
        val lo = RowGenerator.bandLow(sizes.max())
        val hi = RowGenerator.bandHigh(sizes.max())
        val shapes = shapes(kind, d, reach).toMutableList()
        while (shapes.isNotEmpty()) {
            val shape = shapes.removeAt(floor(rng.nextDouble() * shapes.size).toInt())
            var from = lo - shape.steps.minOf { it.dy }
            var to = hi - shape.steps.maxOf { it.dy }
            prev?.forEachIndexed { j, p ->
                if (p == null) return@forEachIndexed
                val k = Tuning.SWITCH_FACTOR.pow(shape.steps[0].open.minOf { abs(it - j) }) * MARGIN
                from = max(from, p.center - reach.maxDrop * k)
                to = min(to, p.center + reach.maxRise * k)
            }
            if (from > to) continue
            val base = from + rng.nextDouble() * (to - from)
            val rows = shape.steps.mapIndexed { i, s ->
                List(3) { lane -> if (lane in s.open) GapSpec(SimMath.clamp(base + s.dy, lo, hi), sizes[i]) else null }
            }
            return FormationRun(kind, rows, shape.line)
        }
        return null
    }

    /** All mirrored variants of [kind] at tightness [d] (0..1). */
    private fun shapes(kind: Formation, d: Double, reach: Reach): List<Shape> {
        val climb = min(reach.maxRise, reach.maxDrop)
        return when (kind) {
            Formation.Staircase -> {
                val step = climb * Tuning.SWITCH_FACTOR * (0.55 + 0.35 * d)
                listOf(listOf(0, 1, 2), listOf(2, 1, 0)).flatMap { lanes ->
                    listOf(step, -step).map { s -> Shape(lanes) { i -> i * s } }
                }
            }
            Formation.Slalom -> listOf(0 to 1, 1 to 0, 1 to 2, 2 to 1).map { (a, b) ->
                Shape(List(kind.rows) { if (it % 2 == 0) a else b }) { 0.0 }
            }
            Formation.Tunnel -> (0..2).map { lane -> Shape(List(kind.rows) { lane }) { 0.0 } }
            Formation.Wave -> {
                val swing = climb * (0.5 + 0.35 * d)
                (0..2).flatMap { lane ->
                    listOf(swing, -swing).map { s -> Shape(List(kind.rows) { lane }) { i -> if (i % 2 == 0) 0.0 else s } }
                }
            }
            Formation.Funnel -> listOf(listOf(0, 1), listOf(1, 0), listOf(1, 2), listOf(2, 1)).map { pair ->
                Shape(listOf(listOf(0, 1, 2), pair, pair.take(1)).map { Step(it, 0.0) }, List(kind.rows) { pair[0] })
            }
        }
    }
}

/** The next row of a running or newly started formation; null for a random row. */
internal fun GameSimulation.nextFormationRow(): FormationRun? {
    val s = state
    if (s.tutorialActive) return null
    formations.spawning?.let { return it }
    return Formations.maybeStart(formations, s.score, s.gatesSpawned, s.prevGaps, rng).also { formations.spawning = it }
}

/** Where a formation's coin floats on the way from the previous row (0) to its own (1). */
private const val COIN_AT = 2.0 / 3

/** Marks [gate] as the formation's next row and lays the guiding coin line into it. */
internal fun GameSimulation.joinFormation(gate: GateRow, run: FormationRun, spec: List<GapSpec?>, prev: List<GapSpec?>?) {
    val step = run.spawned++
    gate.formation = run
    gate.formationStep = step
    if (run.spawned == run.rows.size) formations.spawning = null

    // One coin per step of the path, none for the entry (its row is reached like a random one):
    // more would pay clearly better than random rows (main-a.md §8.1b).
    if (step == 0) return
    val lane = run.line[step]
    val y = spec[lane]!!.center
    if (run.kind == Formation.Tunnel) {
        placeCoin(WorldConst.LANES[lane], y, gate.z) // straight through the gaps
        return
    }
    // Ahead of the gap, already in its lane and near its height: this is where to go next.
    val fromY = prev!![run.line[step - 1]]!!.center
    placeCoin(WorldConst.LANES[lane], SimMath.lerp(fromY, y, COIN_AT), gate.z + spacing() * (1 - COIN_AT))
}

/** Called while the bird is level with [gate]: entering a formation, or flying it invulnerable. */
internal fun GameSimulation.touchFormation(gate: GateRow) {
    val run = gate.formation ?: return
    if (gate.formationStep == 0 && !gate.passed) formations.flying = run
    if (state.invincible) run.broken = true
}

/** A row was passed; the last one of a cleanly flown formation pays [Tuning.FORMATION_BONUS]. */
internal fun GameSimulation.passFormation(gate: GateRow) {
    val run = gate.formation ?: return
    if (gate.formationStep < run.rows.size - 1) return
    val clean = formations.flying === run && !run.broken
    formations.flying = null
    if (!clean || state.mode != GameMode.Playing) return
    val s = state
    s.coins += Tuning.FORMATION_BONUS
    emit(GameEvent.CoinCollected(s.coins, s.x, s.y, 0.0, Tuning.FORMATION_BONUS))
    emit(GameEvent.Toast(run.kind.textKey, mapOf("n" to Tuning.FORMATION_BONUS)))
    emit(GameEvent.Buzz(20))
    checkMissions()
}
