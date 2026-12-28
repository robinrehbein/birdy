package de.robinrehbein.birdy.view.fx

import de.robinrehbein.birdy.engine.assertClose
import de.robinrehbein.birdy.engine.scene.PerspectiveCamera
import de.robinrehbein.birdy.engine.scene.Scene
import de.robinrehbein.birdy.game.DeathCause
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GameSimulation
import de.robinrehbein.birdy.game.GateRow
import de.robinrehbein.birdy.game.Menu
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.sim.FakeProgress
import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.view.FrameInfo
import de.robinrehbein.birdy.view.bird.BirdView
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FxViewTest {
    private val sim = GameSimulation(FakeProgress(), Random(3)) {}
    private val bird = BirdView()
    private val fx = FxView(bird, Mulberry32(11))
    private val camera = PerspectiveCamera()
    private val scene = Scene()

    init {
        bird.attach(scene)
        fx.attach(scene)
    }

    private fun frame(dt: Double = 1.0 / 60) = FrameInfo(dt, sim.state.time, 0.0, sim, camera)

    @Test
    fun deathFiresFeathersAndBonk() {
        val s = sim.state
        s.mode = GameMode.Dead
        s.x = 3.0; s.y = 4.0
        fx.onEvent(GameEvent.Died(DeathCause.Blocked), sim)
        assertEquals(36, fx.particles.alive)
        assertTrue(fx.impact.mesh.visible)
        assertEquals(3.8f, fx.impact.mesh.position.x)
        assertEquals(4.45f, fx.impact.mesh.position.y)
        assertEquals(-0.6f, fx.impact.mesh.position.z)
        // Feathers use body/body/belly/wing/white of the worn skin.
        val skin = bird.skin
        val allowed = listOf(skin.body, skin.belly, skin.wing, 0xffffff).map { de.robinrehbein.birdy.engine.math.Color.hex(it).linearR }
        repeat(36) { i -> assertTrue(allowed.any { kotlin.math.abs(it - fx.particles.slot(i).color[0]) < 1e-6 }) }
        // Hit-stop: the frame after death only advances the bonk.
        s.hitStop = 0.14
        fx.update(frame())
        val before = fx.particles.slot(0).life
        fx.update(frame())
        assertEquals(before, fx.particles.slot(0).life)
        assertTrue(fx.impact.t > 0.0)
        // Reset clears.
        fx.onEvent(GameEvent.RunStarted(false), sim)
        assertEquals(0, fx.particles.alive)
        assertFalse(fx.impact.mesh.visible)
    }

    @Test
    fun trailEmitsFiftyPerSecondWhilePlaying() {
        val s = sim.state
        s.mode = GameMode.Playing
        s.hold = false
        s.speed = 10.0
        bird.setTrail(Catalog.trails.first { it.id == "sparkle" })
        repeat(60) { fx.update(frame()) }
        assertTrue(fx.trailParticles.alive in 20..50, "alive ${fx.trailParticles.alive}")
        assertEquals(TrailShape.Star, fx.trailParticles.activeShape)
        // No trail while holding or with the "none" trail.
        fx.onEvent(GameEvent.RunStarted(false), sim)
        s.hold = true
        repeat(10) { fx.update(frame()) }
        assertEquals(0, fx.trailParticles.alive)
        s.hold = false
        bird.setTrail(Catalog.trails[0])
        repeat(10) { fx.update(frame()) }
        assertEquals(0, fx.trailParticles.alive)
    }

    @Test
    fun shopPreviewTrailDriftsBackwards() {
        val s = sim.state
        s.mode = GameMode.Ready
        s.menu = Menu.Shop
        fx.previewTrail = Catalog.trails.first { it.id == "neon" }
        fx.update(frame(0.1))
        assertEquals(5, fx.trailParticles.alive)
        assertEquals(TrailShape.Streak, fx.trailParticles.activeShape)
        // Drift 6 on z: with neon speed 1.4 the z velocity stays positive-biased.
        var sumVz = 0.0
        repeat(5) { sumVz += fx.trailParticles.slot(it).vel[2] }
        assertTrue(sumVz / 5 > 3.0)
        s.menu = Menu.Start
        fx.onEvent(GameEvent.RunStarted(false), sim)
        fx.update(frame(0.1))
        assertEquals(0, fx.trailParticles.alive)
    }

    @Test
    fun rainbowTrailCyclesColorsAndBubblesAreTranslucent() {
        val s = sim.state
        s.mode = GameMode.Ready
        s.menu = Menu.Shop
        val rainbow = Catalog.trails.first { it.id == "rainbow" }
        fx.previewTrail = rainbow
        fx.update(frame(0.1201)) // emits 6 particles (one full cycle)
        assertEquals(6, fx.trailParticles.alive)
        assertEquals(TrailShape.Streak, fx.trailParticles.activeShape)
        assertFalse(fx.trailParticles.material.transparent)
        for (i in 0 until 6) {
            val expected = de.robinrehbein.birdy.engine.math.Color.hex(rainbow.colors[i]).linearR
            assertClose(expected.toDouble(), fx.trailParticles.slot(i).color[0].toDouble(), 1e-5)
        }
        assertTrue(fx.trailParticles.slot(0).pos[0] < fx.trailParticles.slot(5).pos[0], "rainbow fans out laterally")

        fx.onEvent(GameEvent.RunStarted(false), sim)
        fx.previewTrail = Catalog.trails.first { it.id == "bubbles" }
        fx.update(frame(0.0401))
        assertEquals(TrailShape.Bubble, fx.trailParticles.activeShape)
        assertTrue(fx.trailParticles.material.transparent)
        assertClose(0.72, fx.trailParticles.material.opacity.toDouble(), 1e-5)
        assertFalse(fx.trailParticles.material.depthWrite)
    }

    @Test
    fun auraFollowsPowerPrecedence() {
        val s = sim.state
        s.mode = GameMode.Playing
        s.power[PowerType.Mini.ordinal] = 2.0
        s.power[PowerType.Magnet.ordinal] = 2.0
        fx.update(frame())
        assertTrue(fx.aura.mesh.visible)
        assertEquals(0xff4a4a, fx.aura.mesh.material.color.getHex())
        s.mode = GameMode.Dead
        fx.update(frame())
        assertFalse(fx.aura.mesh.visible)
    }

    /** Ring opacities over the last second of a mini power-up, 60 frames. */
    private fun endingOpacities(): List<Float> {
        val s = sim.state
        s.mode = GameMode.Playing
        s.power[PowerType.Mini.ordinal] = 1.0
        return List(60) {
            s.time = it / 60.0
            fx.update(frame())
            fx.aura.mesh.material.opacity
        }
    }

    @Test
    fun auraBlinksWhileThePowerUpRunsOut() {
        val s = sim.state
        s.mode = GameMode.Playing
        s.power[PowerType.Mini.ordinal] = Tuning.POWER_ENDING_TIME
        s.time = 0.2
        fx.update(frame())
        assertEquals(0.85f, fx.aura.mesh.material.opacity, "full strength until then")
        val seen = endingOpacities()
        assertEquals(setOf(0.85f, 0.085f), seen.toSet())
        assertEquals(7, seen.zipWithNext().count { (a, b) -> a != b }, "4 blinks per second")
    }

    @Test
    fun reducedMotionDimsTheEndingAuraWithoutBlinking() {
        fx.reducedMotion = true
        val seen = endingOpacities().toSet()
        assertEquals(1, seen.size)
        assertTrue(seen.single() < 0.5f)
    }

    @Test
    fun starEmitsRainbowTrailAndSpeedLines() {
        val s = sim.state
        s.mode = GameMode.Playing
        s.speed = 10.0
        s.power[PowerType.Star.ordinal] = 2.0
        fx.update(frame())
        assertEquals(2, fx.particles.alive)
        assertTrue(fx.speedLines.mesh.visible)
        assertClose(0.7 * 0.6, fx.speedLines.opacity.toDouble(), 1e-6)
    }

    @Test
    fun feverEmitsJuicyBurstTrailAndSpeedLines() {
        val s = sim.state
        s.mode = GameMode.Playing
        s.hold = false
        s.speed = 18.0
        s.nearChain = 3
        assertTrue(s.feverActive)
        fx.onEvent(de.robinrehbein.birdy.game.GameEvent.NearMiss(3), sim)
        assertEquals(Bursts.feverNearMiss.count, fx.particles.alive)
        fx.update(frame())
        assertTrue(fx.particles.alive > Bursts.feverNearMiss.count, "fever trail particles emitted")
        assertTrue(fx.speedLines.mesh.visible, "speedlines visible in fever")
        assertTrue(fx.speedLines.opacity >= 0.7f * 0.55f - 1e-4f)
    }

    @Test
    fun blobShadowScalesWithHeightAndBird() {
        assertClose(1.0, BlobShadow.scaleFor(0.0, 1.1))
        assertClose(0.9, BlobShadow.scaleFor(5.0, 1.1), 1e-9)
        assertClose(0.5, BlobShadow.scaleFor(20.0, 1.1))
        assertClose(0.9 * 0.6 / 1.1, BlobShadow.scaleFor(5.0, 0.6), 1e-9)
        val s = sim.state
        s.x = -3.0; s.y = 5.0
        s.pose.scaleX = 1.1
        fx.update(frame())
        assertEquals(-3f, fx.blob.mesh.position.x)
        assertClose(0.9, fx.blob.mesh.scale.x.toDouble(), 1e-6)
        assertClose(0.03, fx.blob.mesh.position.y.toDouble(), 1e-6)
    }

    @Test
    fun heightMarkerTelegraphsTheNextRow() {
        val gate = GateRow().apply {
            z = -20.0
            lanes[1].hitLow = 3.0
            lanes[1].hitHigh = 7.0
        }
        val m = HeightMarker()
        val cam = de.robinrehbein.birdy.engine.math.Quat()
        m.update(gate, playing = true, star = false, lane = 1, birdY = 5.0, r = 0.5, tutorial = false, time = 0.0, cameraQuat = cam)
        assertTrue(m.mesh.visible)
        assertEquals(HeightMarker.OK, m.mesh.material.color.getHex())
        assertClose(0.9, m.mesh.material.opacity.toDouble(), 1e-6)
        assertClose(-20 + 1.1 + 0.3, m.mesh.position.z.toDouble(), 1e-5)
        assertClose(20.0 / 14, m.mesh.scale.x.toDouble(), 1e-6)
        // The 0.8 radius factor: 6.6 + 0.4 = 7.0 is not below hitHigh.
        m.update(gate, true, false, 1, 6.6, 0.5, false, 0.0, cam)
        assertEquals(HeightMarker.BAD, m.mesh.material.color.getHex())
        m.update(gate, true, false, 1, 6.59, 0.5, false, 0.0, cam)
        assertEquals(HeightMarker.OK, m.mesh.material.color.getHex())
        gate.lanes[1].blocked = true
        m.update(gate, true, false, 1, 5.0, 0.5, false, 0.0, cam)
        assertEquals(HeightMarker.BAD, m.mesh.material.color.getHex())
        // Hidden with the star, when too far, or not playing.
        m.update(gate, true, true, 1, 5.0, 0.5, false, 0.0, cam)
        assertFalse(m.mesh.visible)
        gate.z = -50.0
        m.update(gate, true, false, 1, 5.0, 0.5, false, 0.0, cam)
        assertFalse(m.mesh.visible)
        gate.z = -40.0
        m.update(gate, true, false, 1, 5.0, 0.5, false, 0.0, cam)
        assertClose(0.9 * 0.5, m.mesh.material.opacity.toDouble(), 1e-6)
        // Tutorial pulse.
        assertClose(1.6 + 0.25 * kotlin.math.sin(8.0), HeightMarker.scaleFor(-10.0, true, 1.0), 1e-12)
        assertTrue(m.mesh.renderOrder == 10 && !m.mesh.material.depthTest)
        assertTrue(m.outline.parent === m.mesh && m.outline.renderOrder == 9)
        assertFalse(m.mesh.material.fog)
        assertTrue(m.outline.material.opacity > 0f)
    }

    @Test
    fun pickupsMirrorSimulation() {
        val s = sim.state
        s.mode = GameMode.Playing
        val pu = sim.pickups.first { it.type == PowerType.Magnet }
        pu.active = true; pu.visible = true
        pu.x = 3.0; pu.y = 6.0; pu.z = -30.0; pu.scale = 1.0
        s.time = 1.0
        fx.update(frame())
        val node = scene.children.first { it.name == "pickup-magnet" && it.visible }
        assertEquals(-30f, node.position.z)
        // Two per type: the original six plus the native shield.
        assertEquals(8, scene.children.count { it.name.startsWith("pickup-") })
        pu.visible = false
        fx.update(frame())
        assertFalse(node.visible)
    }
}
