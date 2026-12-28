package de.robinrehbein.birdy.view.fx

import de.robinrehbein.birdy.engine.math.MathUtil
import de.robinrehbein.birdy.engine.math.Quat
import de.robinrehbein.birdy.engine.math.Vec3
import de.robinrehbein.birdy.engine.mesh.ExtrudeOptions
import de.robinrehbein.birdy.engine.mesh.Primitives
import de.robinrehbein.birdy.engine.mesh.Shape
import de.robinrehbein.birdy.engine.mesh.center
import de.robinrehbein.birdy.engine.mesh.mergeGeometries
import de.robinrehbein.birdy.engine.mesh.setVertexColor
import de.robinrehbein.birdy.engine.scene.BasicMaterial
import de.robinrehbein.birdy.engine.scene.Geometry
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.Node
import de.robinrehbein.birdy.engine.scene.StandardMaterial
import de.robinrehbein.birdy.game.PowerType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * One power-up pickup: spinning icon inside a translucent bubble with a billboard rim
 * (powerups.js `createPowerupPickup` / `animatePickup`).
 */
class PickupVisual(val type: PowerType, rimGeometry: Geometry = sharedRim()) {
    private var rainbow: StandardMaterial? = null
    val icon: Node = when (type) {
        PowerType.Star -> buildStar()
        PowerType.Magnet -> buildMagnet()
        PowerType.Mini -> buildMushroom()
        PowerType.Shield -> buildShield()
    }.apply { scale.setScalar(1.7f) }
    val bubble = Mesh(
        Primitives.sphere(1.15, 16, 12),
        StandardMaterial().apply {
            color.setHex(type.color); transparent = true; opacity = 0.3f; roughness = 0.1f; depthWrite = false
            emissive.setHex(type.color); emissiveIntensity = 0.35f
        },
        "bubble",
    )
    val rim = Mesh(
        rimGeometry,
        BasicMaterial().apply { vertexColors = true; transparent = true; opacity = 0.9f; depthWrite = false },
        "rim",
    ).apply { quaternionOverride = Quat() }
    val group = Node("pickup-${type.id}").apply {
        add(icon, bubble, rim)
        visible = false
    }

    /** `animatePickup(p, time, camera)`: icon spin/bob, rim billboard, star hue cycle. */
    fun animate(time: Double, cameraQuat: Quat?) {
        if (cameraQuat != null) rim.quaternionOverride!!.set(cameraQuat)
        icon.rotation.y = iconRotationY(time).toFloat()
        icon.position.y = iconBobY(time).toFloat()
        rainbow?.let {
            it.color.setHSL(rainbowHue(time), 1.0, 0.55)
            it.emissive.setHSL(rainbowHue(time), 1.0, 0.2)
        }
    }

    private fun mat(color: Int, metalness: Float = 0f) = StandardMaterial().apply {
        this.color.setHex(color); roughness = 0.4f; flatShading = true; this.metalness = metalness
    }

    private fun buildStar(): Node {
        val geo = Primitives.extrude(
            starShape(0.5, 0.22),
            ExtrudeOptions(depth = 0.14, bevelEnabled = true, bevelThickness = 0.06, bevelSize = 0.05, bevelSegments = 1),
        ).center()
        val m = mat(0xffd400).apply { emissive.setHex(0x664400) }
        rainbow = m
        return Mesh(geo, m, "star")
    }

    private fun buildMagnet(): Node {
        val g = Node("magnet")
        val red = mat(0xe53935)
        val metal = mat(0xd9d9d9, metalness = 0.6f)
        g.add(Mesh(Primitives.torus(0.3, 0.12, 6, 12, PI), red).apply { position.y = 0.05f })
        for (side in listOf(-1f, 1f)) {
            g.add(Mesh(Primitives.cylinder(0.12, 0.12, 0.22, 6), red).apply { position.set(side * 0.3f, -0.06f, 0f) })
            g.add(Mesh(Primitives.cylinder(0.12, 0.12, 0.14, 6), metal).apply { position.set(side * 0.3f, -0.24f, 0f) })
        }
        return g
    }

    private fun buildMushroom(): Node {
        val g = Node("mushroom")
        g.add(Mesh(Primitives.sphere(0.42, 10, 6, 0.0, PI * 2, 0.0, PI / 2), mat(0x9b59b6)).apply {
            position.y = 0.02f
            scale.y = 0.85f
        })
        val dotMat = mat(0xffffff)
        val dotGeo = Primitives.sphere(0.085, 8, 6)
        for ((theta, phi) in MUSHROOM_DOTS) {
            val dot = Mesh(dotGeo, dotMat)
            val dir = Vec3().setFromSphericalCoords(1.0, phi, theta)
            val normal = Vec3(dir.x / 0.42f, dir.y / (0.42f * 0.85f), dir.z / 0.42f).normalize()
            dot.position.set(dir.x * 0.415f, dir.y * 0.415f * 0.85f + 0.02f, dir.z * 0.415f)
            dot.quaternionOverride = Quat().setFromUnitVectors(UP, normal)
            dot.scale.set(1f, 0.35f, 1f)
            g.add(dot)
        }
        g.add(Mesh(Primitives.cylinder(0.18, 0.22, 0.34, 8), mat(0xfff3d6)).apply { position.y = -0.15f })
        val eyeMat = mat(0x222222)
        for (side in listOf(-1f, 1f)) {
            g.add(Mesh(Primitives.sphere(0.04, 4, 3), eyeMat).apply { position.set(side * 0.07f, -0.12f, 0.2f) })
        }
        return g
    }

    /** Native addition: a blue heater shield with a white border and a raised gold emblem on both faces. */
    private fun buildShield(): Node {
        val g = Node("shield")
        val plate = { scale: Double, depth: Double, color: Int, glow: Int ->
            Mesh(
                Primitives.extrude(
                    shieldShape(scale),
                    ExtrudeOptions(depth = depth, bevelEnabled = true, bevelThickness = 0.04, bevelSize = 0.04, bevelSegments = 1),
                ).center(),
                mat(color).apply { emissive.setHex(glow) },
            )
        }
        g.add(plate(1.0, 0.12, 0xffffff, 0x444444), plate(0.8, 0.2, 0x1e88e5, 0x0a2a55), plate(0.42, 0.27, 0xffd400, 0x664400))
        return g
    }

    companion object {
        /** `[theta, phi]` of the five cap dots. */
        private val MUSHROOM_DOTS = listOf(0.0 to 0.3, 1.3 to 1.0, 2.8 to 0.9, 4.4 to 1.0, 5.6 to 0.95)
        private val UP = Vec3(0f, 1f, 0f)

        fun iconRotationY(time: Double): Double = time * 2.5
        fun iconBobY(time: Double): Double = sin(time * 3) * 0.12
        fun rainbowHue(time: Double): Double = (time * 0.5) % 1

        /** Forward shrink before the pickup passes the bird (main.js, same formula as coins). */
        fun shrink(z: Double): Double = MathUtil.clamp(1 - (z - 1.5) / 1.5, 0.0, 1.0)

        fun starShape(outer: Double, inner: Double): Shape {
            val shape = Shape()
            for (i in 0 until 10) {
                val r = if (i % 2 == 1) inner else outer
                val a = i / 10.0 * PI * 2 + PI / 2
                if (i == 0) shape.moveTo(cos(a) * r, sin(a) * r) else shape.lineTo(cos(a) * r, sin(a) * r)
            }
            shape.closePath()
            return shape
        }

        /** Heater-shield outline, about 0.9 high at [k] = 1, pointed at the bottom. */
        fun shieldShape(k: Double): Shape {
            val shape = Shape()
            val half = listOf(0.0 to 0.46, 0.38 to 0.34, 0.38 to 0.0, 0.26 to -0.26, 0.0 to -0.48)
            shape.moveTo(half[0].first * k, half[0].second * k)
            for ((x, y) in half.drop(1)) shape.lineTo(x * k, y * k)
            for ((x, y) in half.subList(1, half.size - 1).asReversed()) shape.lineTo(-x * k, y * k)
            shape.closePath()
            return shape
        }

        /** White ring with a plum edge, vertex coloured, merged into one geometry. */
        fun sharedRim(): Geometry = mergeGeometries(
            listOf(
                Primitives.ring(1.14, 1.32, 32).setVertexColor(0xffffff),
                Primitives.ring(1.32, 1.4, 32).setVertexColor(0x543847),
            ),
        )
    }
}
