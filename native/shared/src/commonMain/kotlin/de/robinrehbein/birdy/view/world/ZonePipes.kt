package de.robinrehbein.birdy.view.world

import de.robinrehbein.birdy.engine.math.Color
import de.robinrehbein.birdy.engine.scene.ShaderPatch
import de.robinrehbein.birdy.engine.scene.Uniform
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.meta.PipeColors

/**
 * Zone-specific colours of the free classic pipes. A row keeps the colours of the zone it was
 * spawned in, so they change at the zone boundary without recolouring visible rows.
 */
internal object ZonePipes {
    /**
     * By biome index. 0 is the equipped world's zone and stays the classic green; the others are
     * picked to stand out against that biome's sky, scenery, ground and the teal cactus.
     */
    val colors: List<PipeColors> = listOf(
        Catalog.pipes[0].colors,
        // Autumn forest: plum, against orange foliage and a peach sky.
        PipeColors(pipe = 0x8250b4, light = 0xbc8ee4, dark = 0x532f7c),
        // Canyon: cobalt, against terracotta rocks and a pink sky.
        PipeColors(pipe = 0x2f78c4, light = 0x7fbcee, dark = 0x1d4f8c),
        // Blossom grove: cherry, against bright grass and a mint sky.
        PipeColors(pipe = 0xe65394, light = 0xffabcc, dark = 0xa82d66),
    )

    /**
     * Whether pipes styled [style] take zone colours: only the classic ones. A bought design or a
     * world's own pipes (both resolved by [WorldPicks.pipeFor]) look the same in every zone.
     */
    fun appliesTo(style: PipeColors?): Boolean = style == null || style == Catalog.pipes[0].colors

    /** Palette index into [colors] for a row of [zone] drawn with [style]; 0 = the style itself. */
    fun indexFor(zone: Int, style: PipeColors?): Int = if (appliesTo(style)) zone % Tuning.BIOME_COUNT else 0

    private fun vec3(hex: Int): String {
        val c = Color.hex(hex)
        return "vec3( ${c.linearR}, ${c.linearG}, ${c.linearB} )"
    }

    /**
     * Picks the vertex colour from the zone palette by the vertex's [PipeKit.SLOT] (0 body,
     * 1 highlight, 2 shadow). The index comes from the instance colour's red channel on instanced
     * meshes and from the `pipeZone` uniform otherwise; index 0 keeps the baked colours.
     */
    private val vertexBody: String = buildString {
        append("{\n    float zone = pipeZone;\n")
        append("    #ifdef INSTANCED_COLOR\n    zone = instanceColor.r;\n    vColor = color;\n    #endif\n")
        for (i in 1 until colors.size) {
            val c = colors[i]
            append("    if ( abs( zone - $i.0 ) < 0.5 ) vColor = pipeSlot < 0.5 ? ${vec3(c.pipe)} : ")
            append("( pipeSlot < 1.5 ? ${vec3(c.light)} : ${vec3(c.dark)} );\n")
        }
        append("}\n")
    }

    /** [haze] plus the zone recolouring; [zone] is the palette index of a non-instanced mesh. */
    fun patch(haze: ShaderPatch, zone: Uniform.F) = ShaderPatch(
        key = "${haze.key}-zone-pipes",
        vertexHead = "in float pipeSlot;\nuniform float pipeZone;\n",
        vertexBody = vertexBody,
        fragmentHead = haze.fragmentHead,
        fragmentOutput = haze.fragmentOutput,
        uniforms = LinkedHashMap(haze.uniforms).apply { put("pipeZone", zone) },
    )
}
