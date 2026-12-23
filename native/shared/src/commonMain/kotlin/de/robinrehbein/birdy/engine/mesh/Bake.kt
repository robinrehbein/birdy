package de.robinrehbein.birdy.engine.mesh

import de.robinrehbein.birdy.engine.math.DMat
import de.robinrehbein.birdy.engine.math.Quat
import de.robinrehbein.birdy.engine.scene.Geometry
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.Node

/** Name of the baked bristle attribute (`attribute vec3 spike` in the cactus shader). */
const val SPIKE_ATTRIBUTE = "spike"

/**
 * world.js `bakeGroup(root, spikes)`: flattens every [Mesh] below (and including) [root] into one
 * non-indexed geometry. Each mesh is transformed into [root]'s local space, gets its material colour as a
 * constant linear vertex colour, and keeps only position, normal and colour (plus `spike` when [spikes]:
 * vertices with local Y > 0.01 of meshes with [Mesh.spikeDir] carry that direction, all others zero).
 * Invisible meshes are included, like three.js `traverse`. Instancing on source meshes is ignored.
 */
fun bake(root: Node, spikes: Boolean = false): Geometry {
    val parts = ArrayList<BakePart>()
    collect(root, root, DMat.identity(), parts)
    require(parts.isNotEmpty()) { "bake: no meshes below ${root.name}" }
    // Written straight into the final arrays: scenery is baked during play.
    val floats = parts.sumOf { it.vertexCount } * 3
    val spike = if (spikes) FloatArray(floats) else null
    val g = Geometry(FloatArray(floats), FloatArray(floats), FloatArray(floats))
    var start = 0
    for (p in parts) {
        p.write(g.positions, g.normals!!, g.colors!!, spike, start)
        start += p.vertexCount
    }
    if (spike != null) g.setAttribute(SPIKE_ATTRIBUTE, spike, 3)
    return g
}

private fun collect(node: Node, root: Node, relative: DoubleArray, out: MutableList<BakePart>) {
    val m = if (node === root) relative else DMat.mul(relative, localMatrixD(node))
    if (node is Mesh) out.add(BakePart(node, m))
    for (c in node.children) collect(c, root, m, out)
}

/** One mesh of a [bake] with its matrix [m] relative to the root. */
private class BakePart(private val mesh: Mesh, private val m: DoubleArray) {
    private val src = mesh.geometry.let { if (it.normals != null) it else it.toNonIndexed().computeVertexNormals() }
    val vertexCount = src.indices?.size ?: src.vertexCount

    fun write(positions: FloatArray, normals: FloatArray, colors: FloatArray, spike: FloatArray?, start: Int) {
        val idx = src.indices
        val color = mesh.material.color
        val r = color.linearR; val g = color.linearG; val b = color.linearB
        val spikeDir = if (spike != null) mesh.spikeDir else null
        val normalMatrix = DMat.normalMatrix(m)
        for (i in 0 until vertexCount) {
            val from = (idx?.get(i) ?: i) * 3
            val to = (start + i) * 3
            transformPosition(m, src.positions, from, positions, to)
            transformNormal(normalMatrix, src.normals!!, from, normals, to)
            colors[to] = r; colors[to + 1] = g; colors[to + 2] = b
            if (spikeDir != null && src.positions[from + 1].toDouble() > 0.01) {
                spike!![to] = spikeDir.x; spike[to + 1] = spikeDir.y; spike[to + 2] = spikeDir.z
            }
        }
    }
}

private fun localMatrixD(n: Node): DoubleArray {
    if (!n.matrixAutoUpdate) return DoubleArray(16) { n.localMatrix.e[it].toDouble() }
    val q = n.quaternionOverride
    val qx: Double; val qy: Double; val qz: Double; val qw: Double
    if (q != null) {
        qx = q.x.toDouble(); qy = q.y.toDouble(); qz = q.z.toDouble(); qw = q.w.toDouble()
    } else {
        val t = Quat().setFromEulerXYZ(n.rotation.x, n.rotation.y, n.rotation.z)
        qx = t.x.toDouble(); qy = t.y.toDouble(); qz = t.z.toDouble(); qw = t.w.toDouble()
    }
    return DMat.compose(
        n.position.x.toDouble(), n.position.y.toDouble(), n.position.z.toDouble(),
        qx, qy, qz, qw,
        n.scale.x.toDouble(), n.scale.y.toDouble(), n.scale.z.toDouble(),
    )
}
