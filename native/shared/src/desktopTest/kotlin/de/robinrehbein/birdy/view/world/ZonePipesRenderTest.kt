package de.robinrehbein.birdy.view.world

import de.robinrehbein.birdy.game.GapSpec
import de.robinrehbein.birdy.game.sim.GateRows
import de.robinrehbein.birdy.meta.Catalog
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The zone recolouring of the pipe shader, through real GL. */
class ZonePipesRenderTest {
    private val wall = listOf(GapSpec(3.0, 2.0), GapSpec(3.0, 2.0), GapSpec(3.0, 2.0))

    private fun WorldShotKit.shot(zone: Int, fading: Boolean = false): Shot {
        row(0, -6.0, wall, cloud = -1, time = 0.0, beat = 0.0).apply {
            this.zone = zone
            passed = fading
            GateRows.setOpacity(this, if (fading) 0.9 else 1.0)
        }
        sync(0.0)
        return render()
    }

    /** Pixels that differ clearly between two shots. */
    private fun changed(a: Shot, b: Shot) = a.argb.indices.count { !near(a.argb[it], b.argb[it], 24) }

    @Test
    fun zoneColoursForInstancedAndFadingRows(): Unit = WorldShotKit().use { k ->
        k.world.setPipeStyle(Catalog.pipes[0].colors)
        for (fading in listOf(false, true)) {
            val green = k.shot(0, fading)
            for (zone in 1..3) {
                val s = k.shot(zone, fading)
                assertTrue(changed(green, s) > 5000, "zone $zone fading=$fading: ${changed(green, s)} pixels changed")
            }
            // Back in zone 1 the render is exactly the classic one again.
            assertContentEquals(green.argb, k.shot(4, fading).argb)
        }
        assertEquals(0, changed(k.shot(2), k.shot(2)))
        // A lost GL context changes nothing: colours live in CPU data and uniforms.
        val before = k.shot(2)
        k.renderer.onContextCreated()
        assertEquals(0, changed(before, k.shot(2)))
    }

    @Test
    fun boughtPipesLookTheSameInEveryZone(): Unit = WorldShotKit().use { k ->
        k.world.setPipeStyle(Catalog.pipes.first { it.id == "orange" }.colors)
        assertContentEquals(k.shot(0).argb, k.shot(2).argb)
    }
}
