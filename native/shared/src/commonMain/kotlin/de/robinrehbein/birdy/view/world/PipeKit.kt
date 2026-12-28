package de.robinrehbein.birdy.view.world

import de.robinrehbein.birdy.engine.mesh.Primitives
import de.robinrehbein.birdy.engine.mesh.bake
import de.robinrehbein.birdy.engine.mesh.translate
import de.robinrehbein.birdy.engine.scene.BasicMaterial
import de.robinrehbein.birdy.engine.scene.Geometry
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.Node
import de.robinrehbein.birdy.engine.scene.ShaderPatch
import de.robinrehbein.birdy.engine.scene.StandardMaterial
import de.robinrehbein.birdy.engine.scene.VertexAttribute
import de.robinrehbein.birdy.engine.scene.Uniform
import de.robinrehbein.birdy.game.WorldConst
import de.robinrehbein.birdy.meta.PipeColors

/**
 * The shared, baked pipe geometries (world.js:560-634) and their colour style. Every gate and the
 * shop preview use these geometries, so [setStyle] restyles all pipes at once by rewriting only
 * the colour attribute; materials registered with [register] get the metal/roughness of the style.
 */
class PipeKit {
    companion object {
        /** Vertex attribute: 0 = [PipeColors.pipe], 1 = light, 2 = dark. */
        const val SLOT = "pipeSlot"
    }

    private val radius = WorldConst.PIPE_RADIUS
    private val lipRadius = radius + 0.25
    private val pipeGeo = Primitives.cylinder(radius, radius, 1.0, 16).translate(0.0, 0.5, 0.0)
    private val lipGeo = Primitives.cylinder(lipRadius, lipRadius, 0.83, 16)
    private val mouthGeo = Primitives.cylinder(radius * 0.85, radius * 0.85, 0.02, 16)
    private val bandGeo = Primitives.cylinder(radius + 0.28, radius + 0.28, 0.14, 16)
    private val stripeGeo = Primitives.box(0.28, 0.99, 0.28).translate(0.0, 0.5, 0.0)
    private val capStripeGeo = Primitives.box(0.32, 0.81, 0.30)

    /** Body with highlight/shadow stripes; origin at the bottom, scale.y = height. */
    val body: Geometry = bodyParts(WorldLook.PIPE_COLORS)
    /** Lip with its dark band below (bottom pipe). */
    val capBelow: Geometry = capParts(WorldLook.PIPE_COLORS, -0.4)
    /** Lip with its dark band above (top pipe). */
    val capAbove: Geometry = capParts(WorldLook.PIPE_COLORS, 0.4)

    init {
        // Which of pipe/light/dark each vertex shows, for the zone colours ([ZonePipes]): bake
        // once more with red/green/blue markers and read them back.
        val marker = PipeColors(0xff0000, 0x00ff00, 0x0000ff)
        tagSlots(body, bodyParts(marker))
        tagSlots(capBelow, capParts(marker, -0.4))
        tagSlots(capAbove, capParts(marker, 0.4))
    }

    private fun tagSlots(target: Geometry, marked: Geometry) {
        val c = marked.colors!!
        val slots = FloatArray(target.vertexCount) { i -> if (c[i * 3] > 0.5f) 0f else if (c[i * 3 + 1] > 0.5f) 1f else 2f }
        target.extraAttributes[SLOT] = VertexAttribute(slots, 1)
    }

    var style: PipeColors? = null
        private set
    private val materials = ArrayList<StandardMaterial>()

    private class Part(val geo: Geometry, val color: Int, val x: Double = 0.0, val y: Double = 0.0, val z: Double = 0.0)

    private fun bakeParts(parts: List<Part>): Geometry {
        val root = Node()
        for (p in parts) {
            root.add(Mesh(p.geo, BasicMaterial().apply { color.setHex(p.color) }).apply {
                position.set(p.x.toFloat(), p.y.toFloat(), p.z.toFloat())
            })
        }
        return bake(root)
    }

    private fun bodyParts(s: PipeColors) = bakeParts(
        listOf(
            Part(pipeGeo, s.pipe),
            Part(stripeGeo, s.light, -radius * 0.57, 0.0, radius * 0.8),
            Part(stripeGeo, s.dark, radius * 0.64, 0.0, radius * 0.75),
        ),
    )

    private fun capParts(s: PipeColors, bandY: Double): Geometry {
        val lipShift = if (bandY < 0) 0.015 else -0.015
        val mouthY = if (bandY < 0) 0.425 else -0.425
        // Keep lipGeo first and bandGeo last (verified by WorldPartsTest.pipeStyleRecolorsSharedGeometry).
        return bakeParts(
            listOf(
                Part(lipGeo, s.pipe, 0.0, lipShift),
                Part(mouthGeo, s.dark, 0.0, mouthY),
                Part(capStripeGeo, s.light, -lipRadius * 0.57, lipShift, lipRadius * 0.8),
                Part(capStripeGeo, s.dark, lipRadius * 0.64, lipShift, lipRadius * 0.75),
                Part(bandGeo, s.dark, 0.0, bandY),
            ),
        )
    }

    /** world.js `setPipeStyle(style)`: recolours the shared geometries in place. */
    fun setStyle(s: PipeColors) {
        recolor(body, bodyParts(s))
        recolor(capBelow, capParts(s, -0.4))
        recolor(capAbove, capParts(s, 0.4))
        style = s
        for (m in materials) apply(m)
    }

    private fun recolor(target: Geometry, fresh: Geometry) {
        fresh.colors!!.copyInto(target.colors!!)
        target.markDirty()
    }

    /** A lit pipe material (world.js `pipeMats` entry) that follows the style's metal flag. */
    fun newMaterial(): StandardMaterial = StandardMaterial().apply {
        vertexColors = true
        roughness = 0.45f
        flatShading = true
    }.also { register(it) }

    fun register(m: StandardMaterial) {
        materials.add(m)
        apply(m)
    }

    private fun apply(m: StandardMaterial) {
        val metal = style?.metal == true
        m.metalness = if (metal) 0.5f else 0f
        m.roughness = if (metal) 0.3f else 0.45f
    }
}

/**
 * world.js `addSkyHaze` + depth readability: above HAZE_START the pipe colour blends into the sky
 * colour seen behind it; rows further behind [nextGateZ] progressively desaturate and blend
 * slightly toward the horizon, while the next active row gets a crisp rim highlight.
 */
internal fun skyHazePatch(
    top: Uniform.C,
    horizon: Uniform.C,
    nextGateZ: Uniform.F = Uniform.F(-999f),
    nextGateActive: Uniform.F = Uniform.F(0f),
) = ShaderPatch(
    key = "sky-haze",
    fragmentHead = "uniform vec3 skyTop;\nuniform vec3 skyHorizon;\nuniform float nextGateZ;\nuniform float nextGateActive;\n",
    fragmentOutput = """
{
    vec3 hazeDir = normalize( vWorldPosition - cameraPosition );
    vec3 skyCol = mix( skyHorizon, skyTop, pow( clamp( hazeDir.y * 1.8, 0.0, 1.0 ), 0.7 ) );
    float refZ = nextGateActive > 0.5 ? nextGateZ : -10.0;
    float depthBehind = max( 0.0, refZ - vWorldPosition.z - 6.0 );
    float desat = smoothstep( 4.0, 68.0, depthBehind ) * 0.52;
    float luma = dot( outgoingLight, vec3( 0.2126, 0.7152, 0.0722 ) );
    outgoingLight = mix( outgoingLight, vec3( luma ), desat );
    float distFade = smoothstep( 12.0, 95.0, depthBehind ) * 0.22;
    outgoingLight = mix( outgoingLight, skyCol, distFade );
    #ifdef LIT
    float isNextRow = nextGateActive * ( 1.0 - smoothstep( 1.6, 2.8, abs( vWorldPosition.z - nextGateZ ) ) );
    float rim = pow( 1.0 - clamp( dot( normalize( normal ), normalize( geometryViewDir ) ), 0.0, 1.0 ), 2.2 );
    outgoingLight += vec3( 0.24, 0.27, 0.20 ) * ( 0.08 + 0.52 * rim ) * isNextRow;
    #endif
    float haze = smoothstep( ${WorldLook.HAZE_START}, ${WorldLook.HAZE_END}, vWorldPosition.y );
    outgoingLight = mix( outgoingLight, skyCol, haze );
}
""",
    uniforms = linkedMapOf(
        "skyTop" to top,
        "skyHorizon" to horizon,
        "nextGateZ" to nextGateZ,
        "nextGateActive" to nextGateActive,
    ),
)
