package de.robinrehbein.birdy.view.fx

import de.robinrehbein.birdy.engine.math.Quat
import de.robinrehbein.birdy.engine.mesh.Primitives
import de.robinrehbein.birdy.engine.mesh.mergeGeometries
import de.robinrehbein.birdy.engine.mesh.setVertexColor
import de.robinrehbein.birdy.engine.scene.BasicMaterial
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.Node
import de.robinrehbein.birdy.engine.scene.StandardMaterial
import de.robinrehbein.birdy.game.PowerType
import kotlin.math.PI
import kotlin.math.sin

/**
 * The shield around the bird (native addition): a faint faceted bubble that lets the bird show
 * through, with a bright billboard rim that carries the silhouette. [pop] blows it up and fades it.
 */
class ShieldBubble {
    private val shell = Mesh(
        Primitives.icosahedron(RADIUS, 1),
        StandardMaterial().apply {
            color.setHex(0x4fc3f7); transparent = true; roughness = 0.15f; flatShading = true; depthWrite = false
            emissive.setHex(PowerType.Shield.color); emissiveIntensity = 0.35f; fog = false
        },
        "shield-shell",
    ).apply { renderOrder = 7 }
    private val rim = Mesh(
        // White inside, the power-up's blue outside: reads on sky, grass and road alike.
        mergeGeometries(
            listOf(
                Primitives.ring(RADIUS * 0.96, RADIUS * 1.01, 40).setVertexColor(0xffffff),
                Primitives.ring(RADIUS * 1.01, RADIUS * 1.09, 40).setVertexColor(PowerType.Shield.color),
            ),
        ),
        BasicMaterial().apply { vertexColors = true; transparent = true; depthWrite = false; fog = false },
        "shield-rim",
    ).apply {
        renderOrder = 8
        quaternionOverride = Quat()
    }
    val group = Node("shield").apply {
        add(shell, rim)
        visible = false
    }

    /** Seconds since [pop]; at least [POP_TIME] = no pop running. */
    var popAge = POP_TIME
        private set

    fun pop() {
        popAge = 0.0
    }

    fun clear() {
        popAge = POP_TIME
        group.visible = false
    }

    /** [active] = the bird holds a shield. [size] is the bird's base scale; ([x], [y], [z]) its position. */
    fun update(active: Boolean, x: Double, y: Double, z: Double, time: Double, dt: Double, size: Double, cameraQuat: Quat) {
        val popping = !active && popAge < POP_TIME
        group.visible = active || popping
        if (!group.visible) return
        var scale = size * (1 + 0.03 * sin(time * 4))
        var alpha = 1.0
        if (popping) {
            val k = popAge / POP_TIME
            scale *= 1 + 0.9 * sin(k * PI / 2)
            alpha = 1 - k
            popAge += dt
        }
        group.position.set(x.toFloat(), y.toFloat(), z.toFloat())
        group.scale.setScalar(scale.toFloat())
        shell.rotation.y = (time * 0.7).toFloat()
        shell.material.opacity = (SHELL_OPACITY * alpha).toFloat()
        rim.quaternionOverride!!.set(cameraQuat)
        rim.material.opacity = (RIM_OPACITY * alpha).toFloat()
    }

    companion object {
        /** Bubble radius in bird units (scaled by the bird's base scale). */
        const val RADIUS = 1.15
        const val POP_TIME = 0.28
        const val SHELL_OPACITY = 0.2
        const val RIM_OPACITY = 0.95
    }
}
