package de.robinrehbein.birdy.view.world

import de.robinrehbein.birdy.engine.math.Quat
import de.robinrehbein.birdy.engine.math.Vec3
import de.robinrehbein.birdy.engine.mesh.ExtrudeOptions
import de.robinrehbein.birdy.engine.mesh.Primitives
import de.robinrehbein.birdy.engine.mesh.Shape
import de.robinrehbein.birdy.engine.mesh.center
import de.robinrehbein.birdy.engine.scene.BasicMaterial
import de.robinrehbein.birdy.engine.scene.Geometry
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.Node
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** Shared primitive geometries of the scenery (world.js `G`, :234-245). */
internal object SceneryGeo {
    val trunk: Geometry by lazy { Primitives.cylinder(0.3, 0.4, 2.0, 6) }
    val leaf: Geometry by lazy { Primitives.icosahedron(1.8, 0) }
    val box: Geometry by lazy { Primitives.box(1.0, 1.0, 1.0) }
    val bush: Geometry by lazy { Primitives.icosahedron(0.8, 0) }
    val rock: Geometry by lazy { Primitives.dodecahedron(0.9, 0) }
    val cactus: Geometry by lazy { Primitives.cylinder(0.35, 0.4, 1.0, 7) }
    val cone: Geometry by lazy { Primitives.cone(1.0, 1.0, 4) }
    val pine: Geometry by lazy { Primitives.cone(1.5, 3.2, 7) }
    val hill: Geometry by lazy { Primitives.icosahedron(1.0, 1) }
    val flower: Geometry by lazy { Primitives.icosahedron(0.22, 0) }
    val lollipopDisc: Geometry by lazy { Primitives.cylinder(1.0, 1.0, 1.0, 12) }
    val gumdrop: Geometry by lazy { Primitives.sphere(0.72, 8, 5, 0.0, PI * 2, 0.0, PI * 0.58) }
    val mushroomSpot: Geometry by lazy { Primitives.sphere(0.36, 8, 5, 0.0, PI * 2, 0.0, PI / 2) }
    val trunkBase: Geometry by lazy { Primitives.cylinder(0.32, 0.56, 0.6, 6) }
    val roofPrism: Geometry by lazy {
        Primitives.extrude(
            Shape().apply {
                moveTo(-0.5, 0.0)
                lineTo(0.5, 0.0)
                lineTo(0.0, 1.0)
                closePath()
            },
            ExtrudeOptions(depth = 1.0, bevelEnabled = false),
        ).center()
    }
}

/**
 * The scenery item generators of world.js (:247-410). [rng] replaces `Math.random()` (unseeded in
 * the game, seeded in tests and screenshots). Call order of the random draws follows the JS.
 */
internal class SceneryItems(private val rng: Random) {
    private val materials = HashMap<Int, BasicMaterial>()

    fun random(): Double = rng.nextDouble()
    fun rand(a: Double, b: Double): Double = a + rng.nextDouble() * (b - a)
    fun pick(colors: IntArray): Int = colors[floor(rng.nextDouble() * colors.size).toInt()]

    /** Colours only matter for baking, so one material per colour (world.js `sceneryMat`). */
    private fun mat(color: Int) = materials.getOrPut(color) { BasicMaterial().apply { this.color.setHex(color) } }

    fun mesh(
        geo: Geometry, color: Int,
        x: Double = 0.0, y: Double = 0.0, z: Double = 0.0,
        sx: Double = 1.0, sy: Double = sx, sz: Double = sx,
    ): Mesh = Mesh(geo, mat(color)).apply {
        position.set(x.toFloat(), y.toFloat(), z.toFloat())
        scale.set(sx.toFloat(), sy.toFloat(), sz.toFloat())
    }

    private fun group(vararg nodes: Node): Node = Node().apply { add(*nodes) }

    fun tree(leafColors: IntArray, trunk: Int = 0x8b5a2b): Node {
        val g = Node()
        g.add(
            mesh(SceneryGeo.trunkBase, trunk, 0.0, 0.3),
            mesh(SceneryGeo.trunk, trunk, 0.0, 1.25, 0.0, 0.85, 1.25, 0.85),
        )
        val s = rand(0.92, 1.28)
        g.add(
            mesh(SceneryGeo.leaf, pick(leafColors), 0.0, 3.15, 0.0, s),
            mesh(SceneryGeo.leaf, pick(leafColors), rand(0.62, 1.0), 3.55, rand(-0.4, 0.4), s * rand(0.66, 0.80)),
            mesh(SceneryGeo.leaf, pick(leafColors), -rand(0.58, 0.92), 2.75, rand(-0.45, 0.45), s * rand(0.60, 0.74)),
        )
        return g
    }

    fun bush(colors: IntArray, flowers: IntArray? = null): Node {
        val b = Node()
        val n = 2 + floor(random() * 3).toInt()
        for (i in 0 until n) {
            val x = (i - (n - 1) / 2.0) * 0.55
            val y = rand(0.26, 0.46)
            val z = rand(-0.1, 0.38)
            val s = rand(0.75, 1.22) * (if (i == n / 2) 1.08 else 0.94)
            b.add(mesh(SceneryGeo.bush, pick(colors), x, y, z, s, s * 0.78, s))
            if (flowers != null) {
                b.add(mesh(SceneryGeo.flower, pick(flowers), x + rand(-0.26, 0.26), y + 0.48 * s, z + rand(-0.18, 0.24)))
            }
        }
        return b
    }

    private fun addWindowGrid(
        b: Node,
        w: Double,
        d: Double,
        yStart: Double,
        yEnd: Double,
        yStep: Double,
        paneW: Double,
        paneH: Double,
        windowColor: Int,
        altColors: IntArray,
        warmColor: Int,
        warmChance: Double,
        withSills: Boolean,
        sides: Boolean = true,
    ) {
        fun paneColor(): Int = when {
            random() < warmChance -> warmColor
            altColors.isNotEmpty() && random() < 0.35 -> pick(altColors)
            else -> windowColor
        }
        val colsX = if (w >= 6.0) 3 else 2
        val spanX = w * 0.64
        val colsZ = if (d >= 6.0) 3 else 2
        val spanZ = d * 0.64
        var y = yStart
        while (y < yEnd) {
            for (c in 0 until colsX) {
                val wx = if (colsX == 1) 0.0 else -spanX / 2 + spanX * c / (colsX - 1)
                b.add(mesh(SceneryGeo.box, paneColor(), wx, y, d / 2 + 0.03, paneW, paneH, 0.14))
                if (withSills) {
                    b.add(mesh(SceneryGeo.box, 0xffffff, wx, y - paneH / 2 - 0.06, d / 2 + 0.08, paneW + 0.20, 0.16, 0.24))
                }
            }
            if (sides) {
                for (side in intArrayOf(-1, 1)) {
                    for (c in 0 until colsZ) {
                        val wz = if (colsZ == 1) 0.0 else -spanZ / 2 + spanZ * c / (colsZ - 1)
                        b.add(mesh(SceneryGeo.box, paneColor(), side * (w / 2 + 0.03), y, wz, 0.14, paneH, paneW))
                        if (withSills) {
                            b.add(mesh(SceneryGeo.box, 0xffffff, side * (w / 2 + 0.08), y - paneH / 2 - 0.06, wz, 0.24, 0.16, paneW + 0.20))
                        }
                    }
                }
            }
            y += yStep
        }
    }

    fun building(colors: IntArray, windowColor: Int, roof: Int? = null): Node {
        val b = Node()
        if (roof != null) {
            // Charming low-poly villa/townhouse with plinth, individual framed windows, awning, pitched roof & chimney.
            val w = rand(4.4, 7.6)
            val h = rand(4.6, 8.6)
            val d = rand(4.6, 7.8)
            val wall = pick(colors)
            b.add(
                mesh(SceneryGeo.box, wall, 0.0, h / 2, 0.0, w, h, d),
                mesh(SceneryGeo.box, 0xd8cfc2, 0.0, 0.375, 0.0, w + 0.30, 0.75, d + 0.30),
                mesh(SceneryGeo.box, 0xffffff, 0.0, h - 0.15, 0.0, w + 0.45, 0.30, d + 0.45),
            )
            addWindowGrid(
                b, w, d,
                yStart = 2.05, yEnd = h - 1.0, yStep = 2.15,
                paneW = 0.92, paneH = 1.12,
                windowColor = windowColor, altColors = intArrayOf(),
                warmColor = 0xffe6a3, warmChance = 0.22,
                withSills = true,
            )
            // Ground-floor wooden door + colored awning on +Z front.
            b.add(
                mesh(SceneryGeo.box, 0x8c5a3c, 0.0, 0.95, d / 2 + 0.04, 1.15, 1.75, 0.16),
                mesh(SceneryGeo.box, roof, 0.0, 1.95, d / 2 + 0.28, 1.55, 0.24, 0.65),
            )
            val roofH = rand(2.2, 3.1)
            if (random() < 0.65) {
                val r = mesh(SceneryGeo.roofPrism, roof, 0.0, h + roofH / 2 - 0.04, 0.0, w + 1.0, roofH, d + 0.9)
                if (random() < 0.35) r.rotation.y = (PI / 2).toFloat()
                b.add(r)
            } else {
                val r = mesh(SceneryGeo.cone, roof, 0.0, h + 1.38, 0.0, w * 0.88, 2.8, d * 0.88)
                r.rotation.y = (PI / 4).toFloat()
                b.add(r)
            }
            if (random() < 0.70) {
                val cx = (if (random() < 0.5) -1 else 1) * w * 0.24
                val cz = rand(-d * 0.22, d * 0.12)
                b.add(
                    mesh(SceneryGeo.box, 0xd8cfc2, cx, h + roofH * 0.55 + 0.45, cz, 0.70, 1.65, 0.70),
                    mesh(SceneryGeo.box, 0x8c5a3c, cx, h + roofH * 0.55 + 1.32, cz, 0.84, 0.22, 0.84),
                )
            }
        } else {
            // Modern City Park skyline tower with lobby plinth, individual window bays, setback tier & spire.
            val w = rand(4.5, 8.2)
            val h = rand(7.5, 22.0)
            val d = rand(4.5, 8.0)
            val wall = pick(colors)
            b.add(
                mesh(SceneryGeo.box, wall, 0.0, h / 2, 0.0, w, h, d),
                mesh(SceneryGeo.box, 0xb4d5da, 0.0, 0.75, 0.0, w + 0.4, 1.5, d + 0.4),
            )
            val hasSetback = h > 13.5
            val lowerTop = if (hasSetback) h * 0.72 else h
            addWindowGrid(
                b, w, d,
                yStart = 2.6, yEnd = lowerTop - 1.1, yStep = 2.35,
                paneW = 0.95, paneH = 1.15,
                windowColor = windowColor, altColors = intArrayOf(0xdaf4f8),
                warmColor = 0xffebb3, warmChance = 0.18,
                withSills = false,
            )
            if (hasSetback) {
                val sw = w * 0.76
                val sd = d * 0.76
                val sh = h * 0.28
                b.add(
                    mesh(SceneryGeo.box, 0xf2fbfa, 0.0, lowerTop + 0.18, 0.0, w + 0.36, 0.36, d + 0.36),
                    mesh(SceneryGeo.box, wall, 0.0, lowerTop + sh / 2, 0.0, sw, sh, sd),
                )
                // Clean upper window row on setback tier.
                val topY = lowerTop + sh * 0.55
                if (sh > 2.2) {
                    b.add(mesh(SceneryGeo.box, 0xdaf4f8, 0.0, topY, sd / 2 + 0.03, sw * 0.56, 1.1, 0.14))
                    b.add(mesh(SceneryGeo.box, windowColor, sw / 2 + 0.03, topY, 0.0, 0.14, 1.1, sd * 0.56))
                    b.add(mesh(SceneryGeo.box, windowColor, -sw / 2 - 0.03, topY, 0.0, 0.14, 1.1, sd * 0.56))
                }
                b.add(mesh(SceneryGeo.box, 0xe9f5f2, 0.0, h + 0.20, 0.0, sw + 0.32, 0.40, sd + 0.32))
            } else {
                b.add(mesh(SceneryGeo.box, 0xe9f5f2, 0.0, h + 0.22, 0.0, w + 0.36, 0.44, d + 0.36))
            }
            if (random() < 0.65) {
                val topSpanW = if (hasSetback) w * 0.76 else w
                val topSpanD = if (hasSetback) d * 0.76 else d
                val pw = topSpanW * rand(0.32, 0.5)
                val pd = topSpanD * rand(0.32, 0.5)
                val ph = rand(1.1, 2.4)
                val px = rand(-topSpanW * 0.14, topSpanW * 0.14)
                val pz = rand(-topSpanD * 0.14, topSpanD * 0.14)
                b.add(mesh(SceneryGeo.box, 0xc4e3e6, px, h + 0.42 + ph / 2, pz, pw, ph, pd))
                if (random() < 0.55) {
                    val ah = rand(1.6, 3.2)
                    b.add(mesh(SceneryGeo.box, 0x9ad4dc, px, h + 0.42 + ph + ah / 2, pz, 0.22, ah, 0.22))
                }
            }
        }
        return b
    }

    fun cactus(): Node {
        val c = Node()
        val h = rand(2.2, 3.6)
        val green = pick(intArrayOf(0x4f9d3a, 0x5cae45, 0x3f8a33))
        c.add(mesh(SceneryGeo.cactus, green, 0.0, h / 2, 0.0, 1.0, h, 1.0))
        for (side in intArrayOf(-1, 1)) {
            if (random() < 0.3) continue
            val ah = rand(0.8, 1.4)
            val y = rand(h * 0.4, h * 0.7)
            c.add(mesh(SceneryGeo.cactus, green, side * 0.55, y, 0.0, 0.45, 0.35, 0.45).rotateZ((PI / 2).toFloat()))
            c.add(mesh(SceneryGeo.cactus, green, side * 0.8, y + ah / 2, 0.0, 0.5, ah, 0.5))
        }
        return c
    }

    fun mesa(): Node {
        val m = Node()
        val w = rand(6.0, 11.0)
        val d = rand(6.0, 10.0)
        var y = 0.0
        val layers = 2 + floor(random() * 3).toInt()
        for (i in 0 until layers) {
            val h = rand(2.5, 5.0)
            val k = 1 - i * 0.12
            m.add(mesh(SceneryGeo.box, pick(intArrayOf(0xd9774a, 0xe8915a, 0xc9653f, 0xf0b27a)), 0.0, y + h / 2, 0.0, w * k, h, d * k))
            y += h
        }
        // Asymmetric flanking rock buttress ledge for sculptural canyon silhouettes.
        val side = if (random() < 0.5) -1.0 else 1.0
        val bh = y * rand(0.35, 0.58)
        m.add(mesh(SceneryGeo.box, pick(intArrayOf(0xd9774a, 0xc9653f, 0xe8915a)), side * w * 0.42, bh / 2, rand(-d * 0.15, d * 0.15), w * 0.45, bh, d * 0.62))
        return m
    }

    fun hill(colors: IntArray): Node {
        val s = rand(4.0, 7.0)
        val g = Node()
        g.add(mesh(SceneryGeo.hill, pick(colors), 0.0, s * 0.25, 0.0, s * 1.4, s * 0.8, s))
        val side = if (random() < 0.5) -1.0 else 1.0
        val ks = s * 0.82
        g.add(mesh(SceneryGeo.hill, pick(colors), side * s * 0.85, ks * 0.18, rand(-s * 0.25, s * 0.25), ks * 1.15, ks * 0.65, ks * 0.9))
        return g
    }

    fun snowman(): Node {
        val g = Node()
        g.add(
            mesh(SceneryGeo.hill, 0xffffff, 0.0, 0.7, 0.0, 0.8),
            mesh(SceneryGeo.hill, 0xffffff, 0.0, 1.75, 0.0, 0.55),
            mesh(SceneryGeo.hill, 0xffffff, 0.0, 2.5, 0.0, 0.38),
        )
        g.add(mesh(SceneryGeo.cone, 0xff8a1f, 0.0, 2.5, 0.45, 0.1, 0.4, 0.1).rotateX((PI / 2).toFloat()))
        for (x in doubleArrayOf(-0.13, 0.13)) g.add(mesh(SceneryGeo.flower, 0x2e2530, x, 2.62, 0.33, 0.25))
        g.add(mesh(SceneryGeo.flower, 0x2e2530, 0.0, 1.85, 0.52, 0.24))
        g.add(mesh(SceneryGeo.flower, 0x2e2530, 0.0, 1.55, 0.56, 0.24))
        g.add(mesh(SceneryGeo.cactus, 0xe8453c, 0.0, 2.08, 0.0, 1.25, 0.22, 1.25))
        g.add(mesh(SceneryGeo.box, 0xe8453c, 0.25, 1.82, 0.36, 0.18, 0.48, 0.10).apply { rotation.z = -0.35f })
        g.add(mesh(SceneryGeo.cactus, 0x2e2530, 0.0, 2.86, 0.0, 1.35, 0.10, 1.35))
        g.add(mesh(SceneryGeo.cactus, 0x2e2530, 0.0, 3.12, 0.0, 0.85, 0.45, 0.85))
        return g
    }

    fun snowyPine(): Node {
        val g = Node()
        val s = rand(0.9, 1.4)
        val green = pick(intArrayOf(0x2f6b4a, 0x3a7a55))
        g.add(mesh(SceneryGeo.trunk, 0x7a4a24, 0.0, 0.5, 0.0, 0.7, 0.5, 0.7))
        g.add(mesh(SceneryGeo.pine, green, 0.0, 1.9 * s, 0.0, s * 1.08, s * 0.85, s * 1.08))
        g.add(mesh(SceneryGeo.pine, green, 0.0, 2.8 * s, 0.0, s * 0.85, s * 0.85, s * 0.85))
        g.add(mesh(SceneryGeo.pine, 0xffffff, 0.0, 3.5 * s, 0.0, s * 0.56, s * 0.46, s * 0.56))
        return g
    }

    fun snowPeak(): Node {
        val g = Node()
        val w = rand(7.0, 12.0)
        val h = rand(9.0, 16.0)
        g.add(mesh(SceneryGeo.cone, pick(intArrayOf(0x9fb4c8, 0xa9bfd6, 0x8fa6bd)), 0.0, h / 2, 0.0, w, h, w))
        g.add(mesh(SceneryGeo.cone, 0xffffff, 0.0, h * 0.8, 0.0, w * 0.42, h * 0.4, w * 0.42))
        val side = if (random() < 0.5) -1.0 else 1.0
        val sw = w * 0.56
        val sh = h * 0.60
        g.add(
            mesh(SceneryGeo.cone, pick(intArrayOf(0x9fb4c8, 0x8fa6bd)), side * w * 0.55, sh / 2, rand(-w * 0.2, w * 0.2), sw, sh, sw),
            mesh(SceneryGeo.cone, 0xffffff, side * w * 0.55, sh * 0.8, 0.0, sw * 0.42, sh * 0.4, sw * 0.42),
        )
        return g
    }

    fun palm(): Node {
        val g = Node()
        val lean = rand(-0.25, 0.25)
        var x = 0.0
        for (i in 0 until 5) {
            val r = 0.8 - i * 0.07
            g.add(mesh(SceneryGeo.trunk, if (i % 2 != 0) 0xa8733f else 0x9a6835, x, 0.5 + i * 0.95, 0.0, r, 0.5, r))
            x += lean
        }
        val top = 4.9
        for (i in 0 until 6) {
            val a = (i / 6.0) * PI * 2
            val leaf = mesh(SceneryGeo.leaf, pick(intArrayOf(0x3fae3a, 0x55c244)), x + cos(a) * 1.3, top - 0.35, sin(a) * 1.3, 0.9, 0.12, 0.35)
            leaf.rotation.y = (-a).toFloat()
            leaf.rotation.z = -0.35f
            g.add(leaf)
        }
        for (i in 0 until 3) g.add(mesh(SceneryGeo.flower, 0x6b4423, x + rand(-0.3, 0.3), top - 0.5, rand(-0.3, 0.3), 1.1))
        return g
    }

    fun lighthouse(): Node {
        val g = Node()
        for (i in 0 until 6) {
            val r = 3.2 - i * 0.2
            g.add(mesh(SceneryGeo.cactus, if (i % 2 != 0) 0xffffff else 0xe8453c, 0.0, 1.0 + i * 2, 0.0, r, 2.0, r))
        }
        g.add(
            mesh(SceneryGeo.cactus, 0x44505c, 0.0, 12.0, 0.0, 2.4 / 0.4, 0.25, 2.4 / 0.4),
            mesh(SceneryGeo.box, 0xfff3a0, 0.0, 12.8, 0.0, 1.4, 1.4, 1.4),
            mesh(SceneryGeo.cone, 0xe8453c, 0.0, 14.3, 0.0, 1.4, 1.6, 1.4),
            // Keeper's cottage at the base.
            mesh(SceneryGeo.box, 0xffffff, 2.6, 1.1, 0.6, 3.0, 2.2, 2.6),
            mesh(SceneryGeo.cone, 0xe8453c, 2.6, 2.95, 0.6, 2.45, 1.5, 2.2).apply { rotation.y = (PI / 4).toFloat() },
        )
        return g
    }

    fun lollipop(): Node {
        val g = Node()
        val h = rand(2.4, 3.6)
        val flavor = pick(intArrayOf(0xff6fa8, 0x7ee0ff, 0xb07eff, 0xffd84a))
        g.add(mesh(SceneryGeo.cactus, 0xffffff, 0.0, h / 2, 0.0, 0.3, h, 0.3))
        val disc = mesh(SceneryGeo.lollipopDisc, flavor, 0.0, h + 1, 0.0, 1.35, 0.35, 1.35)
        disc.rotation.x = (PI / 2).toFloat()
        val inner = mesh(SceneryGeo.lollipopDisc, 0xffffff, 0.0, h + 1, 0.0, 0.82, 0.41, 0.82)
        inner.rotation.x = (PI / 2).toFloat()
        val center = mesh(SceneryGeo.lollipopDisc, flavor, 0.0, h + 1, 0.0, 0.38, 0.46, 0.38)
        center.rotation.x = (PI / 2).toFloat()
        g.add(disc, inner, center)
        return g
    }

    fun candyCane(): Node {
        val g = Node()
        for (i in 0 until 6) g.add(mesh(SceneryGeo.cactus, if (i % 2 != 0) 0xffffff else 0xe8453c, 0.0, 0.25 + i * 0.5, 0.0, 0.45, 0.5, 0.45))
        // Smooth 6-step tightly overlapping curved hook arc.
        val arcR = 0.52
        val steps = 6
        for (idx in 0 until steps) {
            val t = (idx + 0.5) / steps
            val angle = PI - t * PI * 1.12
            val hx = arcR + cos(angle) * arcR
            val hy = 3.0 + sin(angle) * arcR
            val seg = mesh(SceneryGeo.cactus, if (idx % 2 == 0) 0xffffff else 0xe8453c, hx, hy, 0.0, 0.44, 0.38, 0.44)
            seg.rotation.z = (angle - PI).toFloat()
            g.add(seg)
        }
        return g
    }

    fun gumdrops(): Node {
        val g = Node()
        val n = 2 + floor(random() * 3).toInt()
        for (i in 0 until n) {
            g.add(
                mesh(
                    SceneryGeo.gumdrop, pick(intArrayOf(0xff7eb6, 0x7ee0ff, 0xfff07e, 0xb07eff, 0x8ff0a0)),
                    (i - n / 2.0) * 0.9, 0.16, rand(0.0, 0.6), rand(0.6, 0.9), 0.95, rand(0.6, 0.9),
                ),
            )
        }
        return g
    }

    fun iceCreamHill(): Node {
        val s = rand(4.0, 7.0)
        val g = Node()
        g.add(mesh(SceneryGeo.hill, pick(intArrayOf(0xffc2dc, 0xc8f5dc, 0xfff1c8, 0xd9c8ff)), 0.0, s * 0.25, 0.0, s * 1.4, s * 0.8, s))
        // White scalloped frosting/drip cap seated across the upper crown.
        g.add(mesh(SceneryGeo.hill, 0xffffff, 0.0, s * 0.72, 0.0, s * 1.06, s * 0.36, s * 0.78))
        val drips = 7
        for (i in 0 until drips) {
            val a = (i.toDouble() / drips) * PI * 2 + 0.25
            val dropSy = if (i % 2 == 0) s * 0.28 else s * 0.20
            g.add(mesh(SceneryGeo.hill, 0xffffff, cos(a) * s * 0.92, s * 0.60, sin(a) * s * 0.66, s * 0.26, dropSy, s * 0.26))
        }
        // Brighter cherry with glossy highlight dot and tiny green stem.
        val cherryY = s * 1.08
        g.add(mesh(SceneryGeo.hill, 0xe8453c, 0.0, cherryY, 0.0, 0.86))
        g.add(mesh(SceneryGeo.hill, 0xffffff, 0.28, cherryY + 0.34, 0.56, 0.20))
        val stem = mesh(SceneryGeo.cactus, 0x4fa83f, 0.24, cherryY + 1.02, 0.0, 0.16, 0.85, 0.16)
        stem.rotation.z = -0.35f
        g.add(stem)
        return g
    }

    fun mushroom(big: Boolean): Node {
        val g = Node()
        val s = if (big) rand(1.4, 2.2) else rand(0.35, 0.6)
        val cap = pick(intArrayOf(0x7b6cff, 0x3fb7ff, 0xff9f43, 0x2fc6a8))
        g.add(mesh(SceneryGeo.cactus, 0xfff3de, 0.0, 1.2 * s, 0.0, 0.9 * s, 2.4 * s, 0.9 * s))
        g.add(mesh(SceneryGeo.hill, cap, 0.0, 2.5 * s, 0.0, 1.5 * s, 0.75 * s, 1.5 * s))
        if (big) {
            val capY = 2.5 * s
            val rx = 1.5 * s
            val ry = 0.75 * s
            val up = Vec3(0f, 1f, 0f)
            val phi = 0.88
            for (i in 0 until 5) {
                val theta = (i / 5.0) * PI * 2 + 0.4
                val dir = Vec3().setFromSphericalCoords(1.0, phi, theta)
                val normal = Vec3((dir.x / rx).toFloat(), (dir.y / ry).toFloat(), (dir.z / rx).toFloat()).normalize()
                val spot = mesh(
                    SceneryGeo.mushroomSpot, 0xfff6e8,
                    dir.x * rx * 0.98, capY + dir.y * ry * 0.98, dir.z * rx * 0.98,
                    1.0 * s, 0.36 * s, 1.0 * s,
                )
                spot.quaternionOverride = Quat().setFromUnitVectors(up, normal)
                g.add(spot)
            }
            g.add(mesh(SceneryGeo.mushroomSpot, 0xfff6e8, 0.0, capY + ry * 0.98, 0.0, 1.05 * s, 0.36 * s, 1.05 * s))
        }
        return g
    }
}
