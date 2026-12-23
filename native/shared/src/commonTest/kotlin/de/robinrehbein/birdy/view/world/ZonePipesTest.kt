package de.robinrehbein.birdy.view.world

import de.robinrehbein.birdy.engine.scene.Scene
import de.robinrehbein.birdy.game.GapSpec
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GameSimulation
import de.robinrehbein.birdy.game.GateRow
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.sim.FakeProgress
import de.robinrehbein.birdy.game.sim.GateRows
import de.robinrehbein.birdy.meta.Catalog
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZonePipesTest {
    private val classic = Catalog.pipes[0]
    private val open = listOf(GapSpec(5.0, 5.0), GapSpec(5.0, 5.0), GapSpec(5.0, 5.0))

    private fun world() = WorldView(Random(1)).also { it.attach(Scene()) }

    private fun rows(vararg zones: Int) = List(12) { GateRow() }.also { rows ->
        zones.forEachIndexed { i, zone ->
            GateRows.configure(rows[i], -10.0 - 20 * i, open, -1)
            rows[i].zone = zone
        }
    }

    /** Palette index of each instanced bottom body, in row order. */
    private fun WorldView.bodyZones(): List<Int> {
        val d = gates.bottomBodies.instances!!
        return List(d.count) { d.colors!![it * 3].toInt() }
    }

    @Test
    fun onlyTheClassicPipesTakeZoneColours() {
        assertEquals(Catalog.pipes[0].colors, ZonePipes.colors[0], "zone 1 is the classic green")
        assertEquals(Tuning.BIOME_COUNT, ZonePipes.colors.size)
        assertEquals(Tuning.BIOME_COUNT, ZonePipes.colors.toSet().size)
        for (w in Catalog.worlds) for (p in Catalog.pipes) {
            val style = WorldPicks.pipeFor(w, p)
            val expected = p == classic && w.pipes == null
            assertEquals(expected, ZonePipes.appliesTo(style), "${w.id}/${p.id}")
            for (zone in 0 until 9) {
                assertEquals(if (expected) zone % 4 else 0, ZonePipes.indexFor(zone, style), "${w.id}/${p.id} zone $zone")
            }
        }
    }

    @Test
    fun rowsKeepTheColoursOfTheirZone() {
        val world = world()
        world.setPipeStyle(classic.colors)
        val rows = rows(0, 0, 1, 2)
        world.sync(1.0 / 30, 0.0, rows, emptyList())
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1, 1, 1, 2, 2, 2), world.bodyZones())
        for (mesh in listOf(world.gates.bottomLips, world.gates.topBodies, world.gates.topLips)) {
            val d = mesh.instances!!
            assertEquals(world.bodyZones(), List(d.count) { d.colors!![it * 3].toInt() }, mesh.name)
        }
        assertEquals(listOf(0f, 0f, 1f, 2f), world.gates.rows.take(4).map { it.fadeZone.value })
        // A fading row leaves the instances but keeps its colours.
        rows[0].passed = true
        rows[2].passed = true
        GateRows.setOpacity(rows[2], 0.5)
        world.sync(1.0 / 30, 0.0, rows, emptyList())
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 2, 2, 2), world.bodyZones())
        assertEquals(1f, world.gates.rows[2].fadeZone.value)
    }

    @Test
    fun restyleAndReuseResetPooledRows() {
        val world = world()
        world.setPipeStyle(classic.colors)
        val rows = rows(1, 3)
        world.sync(1.0 / 30, 0.0, rows, emptyList())
        assertEquals(listOf(1, 1, 1, 3, 3, 3), world.bodyZones())
        // A bought design (equip or shop preview) wins on rows already in the pool.
        world.setPipeStyle(Catalog.pipes.first { it.id == "blue" }.colors)
        world.sync(1.0 / 30, 0.0, rows, emptyList())
        assertEquals(List(6) { 0 }, world.bodyZones())
        assertEquals(0f, world.gates.rows[1].fadeZone.value)
        world.setPipeStyle(classic.colors)
        world.sync(1.0 / 30, 0.0, rows, emptyList())
        assertEquals(listOf(1, 1, 1, 3, 3, 3), world.bodyZones())
        // Reconfiguring a pooled row forgets its zone.
        GateRows.configure(rows[1], -30.0, open, -1)
        world.sync(1.0 / 30, 0.0, rows, emptyList())
        assertEquals(listOf(1, 1, 1, 0, 0, 0), world.bodyZones())
    }

    @Test
    fun spawnedRowsCarryTheirZone() {
        val sim = GameSimulation(FakeProgress(), Random(3)) { }
        sim.resetGame()
        sim.debug.setGod(true)
        sim.state.hold = false
        fun spawned() = sim.gates.filter { it.active }.sortedByDescending { it.z }
        assertTrue(spawned().all { it.zone == 0 })
        val seen = HashSet<Int>()
        sim.debug.runUntil(200.0) {
            // Rows beyond a pending zone mark already belong to the next zone. (Rows behind the
            // bird may still show the zone just left.)
            for (row in spawned().filter { it.z < 0 }) {
                assertEquals(sim.state.zone + sim.zoneMarks.count { it.z > row.z }, row.zone, "row at ${row.z}")
                seen += row.zone
            }
            sim.state.zone >= 4
        }
        assertEquals(GameMode.Playing, sim.state.mode)
        assertTrue(seen.containsAll(listOf(0, 1, 2, 3, 4)), "$seen")
        sim.resetGame()
        assertTrue(spawned().all { it.zone == 0 }, "a restart begins in zone 1 again")
    }

    @Test
    fun slotsMatchTheBakedColours() {
        val kit = PipeKit()
        for (geo in listOf(kit.body, kit.capBelow, kit.capAbove)) {
            val slots = geo.extraAttributes.getValue(PipeKit.SLOT).data
            assertEquals(geo.vertexCount, slots.size)
            val before = slots.copyOf()
            val byColour = (0 until geo.vertexCount).groupBy({ geo.colors!![it * 3 + 1] }, { slots[it] })
            for (s in byColour.values) assertEquals(1, s.toSet().size)
            kit.setStyle(Catalog.pipes.first { it.id == "candy" }.colors)
            assertContentEquals(before, geo.extraAttributes.getValue(PipeKit.SLOT).data)
            kit.setStyle(classic.colors)
        }
    }
}
