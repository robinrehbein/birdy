package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.engine.scene.PerspectiveCamera
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GameState
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.meta.Settings
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import de.robinrehbein.birdy.platform.StorageKeys
import de.robinrehbein.birdy.view.bird.BirdView
import de.robinrehbein.birdy.view.fx.FxView
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReducedMotionTest {
    @Test
    fun offByDefaultAndTheSystemOnlyDecidesUntilThePlayerChooses() {
        val settings = Settings(MemoryKeyValueStore())
        assertFalse(settings.reducedMotion())
        assertTrue(settings.reducedMotion(default = true))
        settings.setReducedMotion(false)
        assertFalse(settings.reducedMotion(default = true))
    }

    @Test
    fun theCommandIsPersistedPublishedAndRestored() {
        val h = LoopHarness()
        assertFalse(h.ui.reducedMotion)
        h.post(UiCommand.SetReducedMotion(true))
        assertTrue(h.ui.reducedMotion)
        assertEquals("1", h.store.getString(StorageKeys.REDUCED_MOTION))
        assertTrue(LoopHarness(stored = mapOf(StorageKeys.REDUCED_MOTION to "1")).ui.reducedMotion)
        h.post(UiCommand.SetReducedMotion(false))
        assertEquals("0", h.store.getString(StorageKeys.REDUCED_MOTION))
        assertFalse(h.ui.reducedMotion)
    }

    @Test
    fun noFlashOrSpeedLinesButTheSameRun() {
        fun run(reduced: Boolean): Triple<LoopHarness, FxView, List<Float>> {
            val bird = BirdView()
            val fx = FxView(bird, Random(3))
            val h = LoopHarness(
                views = GameViews(bird = bird, fx = fx),
                stored = mapOf(StorageKeys.REDUCED_MOTION to if (reduced) "1" else "0"),
            )
            h.startRun(god = false)
            h.state.speed = 36.0
            h.frame()
            val lines = listOf(fx.speedLines.opacity)
            var flash = 0f
            var shake = 0.0
            var t = 0.0
            while (h.state.mode != GameMode.Over && t < 20) {
                h.frame()
                flash = maxOf(flash, h.ui.flashAlpha)
                shake = maxOf(shake, h.state.shake)
                t += 1.0 / 60
            }
            assertTrue(shake > 0, "the simulation still shakes; only the camera ignores it")
            return Triple(h, fx, lines + flash)
        }
        val (full, _, fullSeen) = run(false)
        val (calm, _, calmSeen) = run(true)
        assertTrue(fullSeen[0] > 0f && fullSeen[1] > 0f, "$fullSeen")
        assertEquals(listOf(0f, 0f), calmSeen)
        assertEquals(full.state.y, calm.state.y)
        assertEquals(full.state.time, calm.state.time)
        assertEquals(full.state.score, calm.state.score)
    }

    @Test
    fun cameraNeitherShakesNorZooms() {
        fun rig(reduced: Boolean, shake: Double): CameraRig {
            val rig = CameraRig(PerspectiveCamera(), Random(1)).apply { resize(1080, 2400); reducedMotion = reduced }
            val s = GameState().apply { mode = GameMode.Playing; speed = 36.0; nearChain = 3; this.shake = shake }
            repeat(30) { rig.update(1.0 / 30, s, null) }
            return rig
        }
        val calm = rig(true, 0.5)
        assertEquals(calm.baseFov.toFloat(), calm.camera.fov)
        assertEquals(rig(true, 0.0).camera.position.x, calm.camera.position.x)
        assertEquals(rig(true, 0.0).camera.position.y, calm.camera.position.y)
        val full = rig(false, 0.5)
        assertTrue(full.camera.fov > calm.camera.fov)
        assertTrue(full.camera.position.x != 0f)
    }
}
