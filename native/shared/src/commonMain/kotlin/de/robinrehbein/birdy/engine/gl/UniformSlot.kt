package de.robinrehbein.birdy.engine.gl

import de.robinrehbein.birdy.engine.math.Color

/**
 * One uniform of a [GlProgram]. Uniform values belong to the program object and survive draws and
 * frames, so a value it already holds is not sent again (most material values never change).
 */
internal class UniformSlot(private val gl: GlApi, private val location: Int) {
    /** False when the linked program doesn't use the uniform; setting it does nothing then. */
    val active: Boolean get() = location >= 0

    // What was last set: [size] says how to read [last] (0 = nothing yet).
    private val last = FloatArray(16)
    private var size = 0

    fun set(v: Int) {
        if (changed(INT, v.toFloat())) gl.uniform1i(location, v)
    }

    fun set(v: Float) {
        if (changed(1, v)) gl.uniform1f(location, v)
    }

    fun set(x: Float, y: Float) {
        if (changed(2, x, y)) gl.uniform2f(location, x, y)
    }

    fun set(x: Float, y: Float, z: Float) {
        if (changed(3, x, y, z)) gl.uniform3f(location, x, y, z)
    }

    fun set(x: Float, y: Float, z: Float, w: Float) {
        if (changed(4, x, y, z, w)) gl.uniform4f(location, x, y, z, w)
    }

    /** sRGB colour [c] times [intensity] as linear rgb; converted only when it changed. */
    fun setLinear(c: Color, intensity: Float) {
        if (!changed(COLOR, c.r, c.g, c.b, intensity)) return
        gl.uniform3f(
            location,
            Color.srgbToLinear(c.r) * intensity,
            Color.srgbToLinear(c.g) * intensity,
            Color.srgbToLinear(c.b) * intensity,
        )
    }

    fun setMatrix3(m: FloatArray) {
        if (changed(m, 9)) gl.uniformMatrix3fv(location, 1, m)
    }

    fun setMatrix4(m: FloatArray) {
        if (changed(m, 16)) gl.uniformMatrix4fv(location, 1, m)
    }

    private fun changed(kind: Int, x: Float, y: Float = 0f, z: Float = 0f, w: Float = 0f): Boolean {
        if (location < 0) return false
        if (size == kind && same(0, x) && same(1, y) && same(2, z) && same(3, w)) return false
        size = kind
        last[0] = x; last[1] = y; last[2] = z; last[3] = w
        return true
    }

    private fun changed(m: FloatArray, count: Int): Boolean {
        if (location < 0) return false
        var differs = size != count
        for (i in 0 until count) if (!same(i, m[i])) differs = true
        if (!differs) return false
        size = count
        m.copyInto(last, 0, 0, count)
        return true
    }

    private fun same(i: Int, v: Float) = last[i].toRawBits() == v.toRawBits()

    private companion object {
        /** [size] markers for values that are not plain float vectors. */
        const val INT = -1
        const val COLOR = -2
    }
}
