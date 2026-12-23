package de.robinrehbein.birdy.view.fx

import de.robinrehbein.birdy.engine.math.Quat
import de.robinrehbein.birdy.engine.scene.Geometry
import de.robinrehbein.birdy.game.GateRow
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** "Fits" and "would crash" must differ in shape, not only in green vs red. */
class HeightMarkerShapeTest {
    /** Whether a triangle of [g] covers the point ([x], [y]) of its XY plane. */
    private fun covers(g: Geometry, x: Float, y: Float): Boolean {
        val p = g.positions
        val idx = g.indices ?: IntArray(g.vertexCount) { it }
        return (idx.indices step 3).any { t ->
            val (a, b, c) = listOf(idx[t], idx[t + 1], idx[t + 2])
            fun side(i: Int, j: Int) = (p[j * 3] - p[i * 3]) * (y - p[i * 3 + 1]) - (p[j * 3 + 1] - p[i * 3 + 1]) * (x - p[i * 3])
            val d = floatArrayOf(side(a, b), side(b, c), side(c, a))
            d.all { it >= 0f } || d.all { it <= 0f }
        }
    }

    @Test
    fun fittingIsARingAndCrashingIsACross() {
        val gate = GateRow().apply { z = -20.0; lanes[1].hitLow = 3.0; lanes[1].hitHigh = 7.0 }
        val m = HeightMarker()
        fun update() = m.update(gate, true, false, 1, 5.0, 0.5, false, 0.0, Quat())

        update()
        val ring = m.mesh.geometry
        for (g in listOf(ring, m.outline.geometry)) {
            assertFalse(covers(g, 0.01f, 0.02f), "the ring is hollow")
            assertTrue(covers(g, 0.35f, 0.01f), "the ring goes all around")
        }

        gate.lanes[1].blocked = true
        update()
        assertSame(m.crossShape, m.mesh.geometry)
        for (g in listOf(m.mesh.geometry, m.outline.geometry)) {
            assertTrue(covers(g, 0.01f, 0.02f), "the cross fills the centre")
            assertTrue(covers(g, 0.3f, 0.31f) && covers(g, -0.3f, 0.31f), "diagonal arms")
            assertFalse(covers(g, 0.35f, 0.01f) || covers(g, 0.01f, 0.35f), "open between the arms")
        }

        // Back again, with the prebuilt shapes (no per-frame allocation).
        gate.lanes[1].blocked = false
        update()
        assertSame(ring, m.mesh.geometry)
        assertSame(m.ringShape, ring)
    }
}
