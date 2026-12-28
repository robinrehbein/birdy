package de.robinrehbein.birdy.view.fx

import de.robinrehbein.birdy.engine.math.Color
import de.robinrehbein.birdy.engine.math.Mat4
import de.robinrehbein.birdy.engine.math.Quat
import de.robinrehbein.birdy.engine.math.Vec3
import de.robinrehbein.birdy.engine.mesh.ExtrudeOptions
import de.robinrehbein.birdy.engine.mesh.Primitives
import de.robinrehbein.birdy.engine.mesh.Shape
import de.robinrehbein.birdy.engine.mesh.center
import de.robinrehbein.birdy.engine.mesh.mergeGeometries
import de.robinrehbein.birdy.engine.mesh.rotateX
import de.robinrehbein.birdy.engine.mesh.rotateZ
import de.robinrehbein.birdy.engine.mesh.scale
import de.robinrehbein.birdy.engine.mesh.translate
import de.robinrehbein.birdy.engine.scene.BasicMaterial
import de.robinrehbein.birdy.engine.scene.Geometry
import de.robinrehbein.birdy.engine.scene.InstanceData
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.meta.TrailItem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Low-poly 3D particle silhouette used by cosmetic flight trails. */
enum class TrailShape {
    Star,
    Heart,
    Bubble,
    Snowflake,
    Shard,
    Streak,
}

/**
 * Cached procedural low-poly geometries for [TrailShape] motifs.
 * Built lazily once and shared by [TrailParticles].
 */
object TrailShapes {
    private val starGeo: Geometry by lazy { buildStar() }
    private val heartGeo: Geometry by lazy { buildHeart() }
    private val bubbleGeo: Geometry by lazy { Primitives.sphere(1.0, 10, 7) }
    private val snowflakeGeo: Geometry by lazy { buildSnowflake() }
    private val shardGeo: Geometry by lazy { buildShard() }
    private val streakGeo: Geometry by lazy { buildStreak() }

    /** Maps a catalog trail ID to its 3D silhouette. */
    fun shapeFor(trailId: String): TrailShape = when (trailId) {
        "sparkle", "stardust", "goldrain" -> TrailShape.Star
        "hearts" -> TrailShape.Heart
        "bubbles" -> TrailShape.Bubble
        "snow" -> TrailShape.Snowflake
        "confetti", "leaves" -> TrailShape.Shard
        "neon", "fire", "rainbow" -> TrailShape.Streak
        else -> TrailShape.Star
    }

    fun geometry(shape: TrailShape): Geometry = when (shape) {
        TrailShape.Star -> starGeo
        TrailShape.Heart -> heartGeo
        TrailShape.Bubble -> bubbleGeo
        TrailShape.Snowflake -> snowflakeGeo
        TrailShape.Shard -> shardGeo
        TrailShape.Streak -> streakGeo
    }

    /** Extruded 4-point star diamond (~unit radius). */
    private fun buildStar(): Geometry {
        val s = Shape()
        val outer = 1.15
        val inner = 0.36
        for (i in 0 until 8) {
            val r = if (i % 2 == 0) outer else inner
            val a = i * (PI / 4.0) + PI / 2.0
            val x = cos(a) * r
            val y = sin(a) * r
            if (i == 0) s.moveTo(x, y) else s.lineTo(x, y)
        }
        s.closePath()
        return Primitives.extrude(
            s,
            ExtrudeOptions(
                curveSegments = 2,
                depth = 0.22,
                bevelEnabled = true,
                bevelThickness = 0.08,
                bevelSize = 0.06,
                bevelSegments = 1,
            ),
        ).center()
    }

    /** Extruded mini 3D heart (~unit radius). */
    private fun buildHeart(): Geometry {
        val s = Shape()
        s.moveTo(0.0, -0.85)
        s.bezierCurveTo(-0.35, -0.55, -1.05, -0.05, -1.05, 0.42)
        s.bezierCurveTo(-1.05, 0.90, -0.50, 1.08, 0.0, 0.58)
        s.bezierCurveTo(0.50, 1.08, 1.05, 0.90, 1.05, 0.42)
        s.bezierCurveTo(1.05, -0.05, 0.35, -0.55, 0.0, -0.85)
        s.closePath()
        return Primitives.extrude(
            s,
            ExtrudeOptions(
                curveSegments = 5,
                depth = 0.26,
                bevelEnabled = true,
                bevelThickness = 0.08,
                bevelSize = 0.05,
                bevelSegments = 1,
            ),
        ).center()
    }

    /** 6-armed crossed crystal snowflake (~unit radius). */
    private fun buildSnowflake(): Geometry = mergeGeometries(
        listOf(
            Primitives.box(2.1, 0.28, 0.14),
            Primitives.box(2.1, 0.28, 0.14).rotateZ(PI / 3.0),
            Primitives.box(2.1, 0.28, 0.14).rotateZ(2.0 * PI / 3.0),
            Primitives.box(0.55, 0.55, 0.18).rotateZ(PI / 4.0),
        ),
    )

    /** Thin flat diamond/leaf shard for confetti and autumn leaves. */
    private fun buildShard(): Geometry {
        val s = Shape()
        s.moveTo(0.0, 0.95)
        s.lineTo(0.62, 0.0)
        s.lineTo(0.0, -0.95)
        s.lineTo(-0.62, 0.0)
        s.closePath()
        return Primitives.extrude(
            s,
            ExtrudeOptions(
                curveSegments = 1,
                depth = 0.12,
                bevelEnabled = false,
            ),
        ).center()
    }

    /** Elongated sleek octahedron/diamond aligned along Z for neon, fire, and rainbow streaks. */
    private fun buildStreak(): Geometry = mergeGeometries(
        listOf(
            Primitives.cone(0.52, 1.85, 4).rotateX(PI / 2.0).translate(0.0, 0.0, 0.925),
            Primitives.cone(0.52, 1.85, 4).rotateX(-PI / 2.0).translate(0.0, 0.0, -0.925),
        ),
    ).scale(0.85, 0.85, 1.0)
}

/**
 * Dedicated pooled instanced mesh for shaped 3D flight trails so [Particles] (used for bursts and
 * verified against `FxGoldenTest`) stays untouched.
 *
 * Switches geometry and material opacity automatically whenever the equipped/previewed trail ID
 * changes. For `rainbow`, emits colors in deterministic spectral order with a tight lateral
 * offset (`x ± 0.16`) so the trail forms a recognizable ribbon stream.
 */
class TrailParticles(private val random: Random, val max: Int = 180) {
    private val life = DoubleArray(max)
    private val maxLife = DoubleArray(max) { 1.0 }
    private val size = DoubleArray(max) { 0.1 }
    private val gravity = DoubleArray(max)
    private val drag = DoubleArray(max)
    private val spin = DoubleArray(max)
    private val pos = DoubleArray(max * 3)
    private val vel = DoubleArray(max * 3)
    /** Linear rgb. */
    private val colors = FloatArray(max * 3)
    private val gentleSpin = BooleanArray(max)
    private var cursor = 0

    private var activeTrailId: String? = null
    var activeShape: TrailShape = TrailShape.Star
        private set
    private var rainbowStep = 0
    private var emittedTrail: TrailItem? = null
    private var emittedDrift = Double.NaN
    private var cachedOptions = EmitOptions()

    /** The living trail particles, packed in slot order. */
    private val instances = InstanceData(max, withColors = true).also { it.count = 0 }
    val material = BasicMaterial()
    val mesh = Mesh(TrailShapes.geometry(TrailShape.Star), material, "trail-particles").also {
        it.instances = instances
        it.visible = false
    }

    private val m = Mat4()
    private val q = Quat()
    private val p = Vec3()
    private val s = Vec3()
    private val color = Color()

    /** Updates mesh geometry and material properties to match [trail]. */
    fun configure(trail: TrailItem) {
        if (activeTrailId == trail.id) return
        activeTrailId = trail.id
        val shape = TrailShapes.shapeFor(trail.id)
        if (activeShape != shape) {
            activeShape = shape
            mesh.geometry = TrailShapes.geometry(shape)
        }
        if (trail.id == "bubbles") {
            material.transparent = true
            material.opacity = 0.72f
            material.depthWrite = false
        } else {
            material.transparent = false
            material.opacity = 1.0f
            material.depthWrite = true
        }
    }

    /** Emits one shaped trail particle at ([x], [y], [z]) tuned to [trail]; shows from the next [update] on. */
    fun emitTrail(x: Double, y: Double, z: Double, trail: TrailItem, drift: Double) {
        if (trail !== emittedTrail || drift != emittedDrift) {
            emittedTrail = trail
            emittedDrift = drift
            cachedOptions = Bursts.trail(trail, drift)
        }
        emitTrail(x, y, z, trail, cachedOptions)
    }

    /** Emits one shaped trail particle using precomputed [o]; shows from the next [update] on. */
    fun emitTrail(x: Double, y: Double, z: Double, trail: TrailItem, o: EmitOptions) {
        if (trail.colors.isEmpty()) return
        configure(trail)
        val i = cursor
        cursor = (cursor + 1) % max

        if (trail.id == "rainbow") {
            val idx = rainbowStep % trail.colors.size
            rainbowStep++
            val t = if (trail.colors.size > 1) idx.toDouble() / (trail.colors.size - 1) - 0.5 else 0.0
            pos[i * 3] = x + t * 0.32
            pos[i * 3 + 1] = y + (random.nextDouble() - 0.5) * 0.08
            pos[i * 3 + 2] = z
            vel[i * 3] = t * 0.22
            vel[i * 3 + 1] = (random.nextDouble() - 0.5) * 0.14
            vel[i * 3 + 2] = o.drift
            val l = o.life * (0.9 + random.nextDouble() * 0.2)
            life[i] = l; maxLife[i] = l
            size[i] = o.size * 1.15
            gravity[i] = o.gravity
            drag[i] = o.drag
            spin[i] = (random.nextDouble() - 0.5) * 0.4
            gentleSpin[i] = true
            color.setHex(trail.colors[idx])
            colors[i * 3] = color.linearR; colors[i * 3 + 1] = color.linearG; colors[i * 3 + 2] = color.linearB
        } else {
            pos[i * 3] = x; pos[i * 3 + 1] = y; pos[i * 3 + 2] = z
            var vx = random.nextDouble() - 0.5
            var vy = random.nextDouble() - 0.5
            var vz = random.nextDouble() - 0.5
            val inv = 1 / sqrt(vx * vx + vy * vy + vz * vz).let { if (it == 0.0) 1.0 else it }
            vx *= inv; vy *= inv; vz *= inv
            val k = o.speed * (0.4 + random.nextDouble() * 0.6) * o.spread
            vel[i * 3] = vx * k; vel[i * 3 + 1] = vy * k; vel[i * 3 + 2] = vz * k + o.drift
            val l = o.life * (0.7 + random.nextDouble() * 0.6)
            life[i] = l; maxLife[i] = l
            size[i] = o.size * (0.6 + random.nextDouble() * 0.8)
            gravity[i] = o.gravity
            drag[i] = o.drag
            val isOriented = activeShape == TrailShape.Streak || activeShape == TrailShape.Heart
            gentleSpin[i] = isOriented
            spin[i] = if (isOriented) (random.nextDouble() - 0.5) * 0.9 else random.nextDouble() * 6
            val hex = trail.colors[floor(random.nextDouble() * trail.colors.size).toInt()]
            color.setHex(hex)
            colors[i * 3] = color.linearR; colors[i * 3 + 1] = color.linearG; colors[i * 3 + 2] = color.linearB
        }
    }

    /** Advances live trail particles by [dt]; [dz] is how far the world scrolled this frame. */
    fun update(dt: Double, dz: Double) {
        var n = 0
        for (i in 0 until max) {
            if (life[i] <= 0) continue
            life[i] -= dt
            vel[i * 3 + 1] += gravity[i] * dt
            val damp = max(0.0, 1 - drag[i] * dt)
            for (c in 0 until 3) {
                vel[i * 3 + c] *= damp
                pos[i * 3 + c] += vel[i * 3 + c] * dt
            }
            pos[i * 3 + 2] += dz
            if (life[i] <= 0) continue
            val k = life[i] / maxLife[i]
            p.set(pos[i * 3].toFloat(), pos[i * 3 + 1].toFloat(), pos[i * 3 + 2].toFloat())
            if (gentleSpin[i]) {
                q.setFromEulerXYZ(0.0, spin[i] * 0.4 * k, spin[i] * k)
            } else {
                q.setFromEulerXYZ(spin[i] * k, spin[i] * 1.3 * k, 0.0)
            }
            s.setScalar(Particles.renderScale(size[i], k).toFloat())
            m.compose(p, q, s)
            instances.setMatrix(n, m)
            colors.copyInto(instances.colors!!, n * 3, i * 3, i * 3 + 3)
            n++
        }
        show(n)
    }

    /** Kills every trail particle and hides all instances. */
    fun clear() {
        life.fill(0.0)
        rainbowStep = 0
        show(0)
    }

    private fun show(count: Int) {
        instances.count = count
        mesh.visible = count > 0
        if (count > 0) instances.markDirty()
    }

    /** Snapshot of one slot for tests and debugging. */
    fun slot(i: Int): Particles.Slot = Particles.Slot(
        life[i], maxLife[i], size[i], gravity[i], drag[i], spin[i],
        pos.copyOfRange(i * 3, i * 3 + 3), vel.copyOfRange(i * 3, i * 3 + 3),
        colors.copyOfRange(i * 3, i * 3 + 3),
    )

    /** Number of trail particles still alive. */
    val alive: Int get() = life.count { it > 0 }
}
