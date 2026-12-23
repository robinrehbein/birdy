package de.robinrehbein.birdy.perf

import de.robinrehbein.birdy.engine.gl.GlRenderTarget
import de.robinrehbein.birdy.engine.gl.GlRenderer
import de.robinrehbein.birdy.engine.gl.HeadlessEglContext
import de.robinrehbein.birdy.engine.gl.LwjglGl
import de.robinrehbein.birdy.engine.mesh.Primitives
import de.robinrehbein.birdy.engine.scene.BasicMaterial
import de.robinrehbein.birdy.engine.scene.DirectionalLight
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.PerspectiveCamera
import de.robinrehbein.birdy.engine.scene.Scene
import de.robinrehbein.birdy.engine.scene.ShaderPatch
import de.robinrehbein.birdy.engine.scene.StandardMaterial
import kotlin.test.Test
import kotlin.test.assertEquals

/** Shaders are linked before they are needed, also when the scene changes after the first frame. */
class LinkAheadTest {
    private class Stage(val gl: CountingGl) {
        val renderer = GlRenderer(gl)
        val scene = Scene()
        val camera = PerspectiveCamera().apply { position.set(0f, 0f, 5f); updateProjection() }
        val body = Mesh(Primitives.icosahedron(1.0, 0), StandardMaterial(), "body")
        val pickup = Mesh(Primitives.icosahedron(1.0, 0), BasicMaterial(), "pickup").apply { visible = false }

        init {
            renderer.onContextCreated()
            renderer.defaultFramebuffer = (renderer.createRenderTarget(32, 32, 0) as GlRenderTarget).drawFbo
            renderer.setSurfaceSize(32, 32)
        }

        fun fill() {
            scene.add(DirectionalLight(0xffffff, 2f).apply { position.set(0f, 5f, 5f); castShadow = true })
            scene.add(body)
            scene.add(pickup)
        }

        fun frames(n: Int) = repeat(n) { renderer.render(scene, camera, null) }

        /** Shaders linked while [block] runs. */
        fun links(block: () -> Unit): Int {
            val before = gl.programLinks
            block()
            return gl.programLinks - before
        }
    }

    private fun stage(test: Stage.() -> Unit) = HeadlessEglContext().use { Stage(CountingGl(LwjglGl())).test() }

    @Test
    fun framesBeforeBootDoNotEndIt() = stage {
        frames(3) // the storage migration runs, the scene is still empty
        fill()
        frames(20)
        assertEquals(0, links { pickup.visible = true; frames(1) }, "first pickup")
        assertEquals(2, renderer.stats.drawCalls, "body and pickup are drawn")
        assertEquals(0, links { renderer.shadowsEnabled = false; frames(1) }, "shadows off")
    }

    @Test
    fun aSkinEquippedLaterIsLinkedWithoutShadowsToo() = stage {
        fill()
        frames(20)
        body.material.patch = ShaderPatch("late-skin", fragmentColor = "diffuseColor.r *= 0.5;")
        assertEquals(2, links { frames(5) }, "the skin with and without shadows")
        assertEquals(0, links { renderer.shadowsEnabled = false; frames(1) }, "shadows off")
    }
}
