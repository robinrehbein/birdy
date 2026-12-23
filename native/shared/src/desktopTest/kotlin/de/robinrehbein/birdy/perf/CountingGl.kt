package de.robinrehbein.birdy.perf

import de.robinrehbein.birdy.engine.gl.GL
import de.robinrehbein.birdy.engine.gl.GlApi

/** Counts the GL calls that cost driver time on phones and forwards everything to [gl]. */
internal class CountingGl(private val gl: GlApi) : GlApi by gl {
    var draws = 0L
    var triangles = 0L
    var programBinds = 0L
    var uniforms = 0L
    /** Uniform uploads whose value the program already had. */
    var redundantUniforms = 0L
    var bufferUploads = 0L
    var bufferBytes = 0L
    var textureUploads = 0L
    var textureBinds = 0L
    var vaoBinds = 0L
    var attribCalls = 0L
    var stateCalls = 0L
    /** Shaders linked so far; never reset, a link during play is a visible hitch. */
    var programLinks = 0
        private set

    private var program = 0
    private val values = HashMap<Long, List<Any>>()

    fun reset() {
        draws = 0; triangles = 0; programBinds = 0; uniforms = 0; redundantUniforms = 0; bufferUploads = 0
        bufferBytes = 0; textureUploads = 0; textureBinds = 0; vaoBinds = 0; attribCalls = 0; stateCalls = 0
    }

    /** All counters by name, in report order. */
    fun counters(): Map<String, Long> = linkedMapOf(
        "draw calls" to draws, "triangles" to triangles, "program binds" to programBinds,
        "uniform uploads" to uniforms, "  of them redundant" to redundantUniforms,
        "buffer uploads" to bufferUploads, "buffer bytes" to bufferBytes, "texture uploads" to textureUploads,
        "texture binds" to textureBinds, "vao binds" to vaoBinds, "vertex attrib calls" to attribCalls,
        "state calls" to stateCalls,
        "all calls" to draws + programBinds + uniforms + bufferUploads + textureUploads + textureBinds + vaoBinds + attribCalls + stateCalls,
    )

    private fun uniform(location: Int, vararg v: Any) {
        uniforms++
        val key = program.toLong() shl 32 or (location.toLong() and 0xffffffffL)
        val now = v.asList()
        if (values.put(key, now) == now) redundantUniforms++
    }

    override fun linkProgram(program: Int) { programLinks++;  gl.linkProgram(program) }
    override fun useProgram(program: Int) { programBinds++; this.program = program; gl.useProgram(program) }
    override fun uniform1i(location: Int, v: Int) { uniform(location, v); gl.uniform1i(location, v) }
    override fun uniform1f(location: Int, v: Float) { uniform(location, v); gl.uniform1f(location, v) }
    override fun uniform2f(location: Int, x: Float, y: Float) { uniform(location, x, y); gl.uniform2f(location, x, y) }
    override fun uniform3f(location: Int, x: Float, y: Float, z: Float) { uniform(location, x, y, z); gl.uniform3f(location, x, y, z) }
    override fun uniform4f(location: Int, x: Float, y: Float, z: Float, w: Float) {
        uniform(location, x, y, z, w)
        gl.uniform4f(location, x, y, z, w)
    }
    override fun uniform3fv(location: Int, count: Int, v: FloatArray) { uniform(location, v.toList()); gl.uniform3fv(location, count, v) }
    override fun uniformMatrix3fv(location: Int, count: Int, v: FloatArray) { uniform(location, v.toList()); gl.uniformMatrix3fv(location, count, v) }
    override fun uniformMatrix4fv(location: Int, count: Int, v: FloatArray) { uniform(location, v.toList()); gl.uniformMatrix4fv(location, count, v) }

    override fun bufferData(target: Int, data: FloatArray, count: Int, usage: Int) { buffer(count); gl.bufferData(target, data, count, usage) }
    override fun bufferData(target: Int, data: IntArray, count: Int, usage: Int) { buffer(count); gl.bufferData(target, data, count, usage) }
    override fun bufferSubData(target: Int, offsetBytes: Int, data: FloatArray, count: Int) { buffer(count); gl.bufferSubData(target, offsetBytes, data, count) }
    private fun buffer(count: Int) { bufferUploads++; bufferBytes += count * 4L }

    override fun texImage2D(target: Int, level: Int, internalFormat: Int, width: Int, height: Int, format: Int, type: Int, pixels: ByteArray?) {
        textureUploads++
        gl.texImage2D(target, level, internalFormat, width, height, format, type, pixels)
    }
    override fun bindTexture(target: Int, texture: Int) { textureBinds++; gl.bindTexture(target, texture) }
    override fun activeTexture(unit: Int) { stateCalls++; gl.activeTexture(unit) }

    override fun bindVertexArray(array: Int) { vaoBinds++; gl.bindVertexArray(array) }
    override fun bindBuffer(target: Int, buffer: Int) { attribCalls++; gl.bindBuffer(target, buffer) }
    override fun enableVertexAttribArray(index: Int) { attribCalls++; gl.enableVertexAttribArray(index) }
    override fun disableVertexAttribArray(index: Int) { attribCalls++; gl.disableVertexAttribArray(index) }
    override fun vertexAttribPointer(index: Int, size: Int, type: Int, normalized: Boolean, strideBytes: Int, offsetBytes: Int) {
        attribCalls++
        gl.vertexAttribPointer(index, size, type, normalized, strideBytes, offsetBytes)
    }
    override fun vertexAttribDivisor(index: Int, divisor: Int) { attribCalls++; gl.vertexAttribDivisor(index, divisor) }

    override fun enable(cap: Int) { stateCalls++; gl.enable(cap) }
    override fun disable(cap: Int) { stateCalls++; gl.disable(cap) }
    override fun depthMask(flag: Boolean) { stateCalls++; gl.depthMask(flag) }
    override fun colorMask(r: Boolean, g: Boolean, b: Boolean, a: Boolean) { stateCalls++; gl.colorMask(r, g, b, a) }
    override fun blendFuncSeparate(srcRgb: Int, dstRgb: Int, srcAlpha: Int, dstAlpha: Int) {
        stateCalls++
        gl.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha)
    }
    override fun blendEquation(mode: Int) { stateCalls++; gl.blendEquation(mode) }
    override fun cullFace(mode: Int) { stateCalls++; gl.cullFace(mode) }
    override fun frontFace(mode: Int) { stateCalls++; gl.frontFace(mode) }

    override fun drawArrays(mode: Int, first: Int, count: Int) { draw(mode, count, 1); gl.drawArrays(mode, first, count) }
    override fun drawElements(mode: Int, count: Int, type: Int, offsetBytes: Int) { draw(mode, count, 1); gl.drawElements(mode, count, type, offsetBytes) }
    override fun drawArraysInstanced(mode: Int, first: Int, count: Int, instances: Int) {
        draw(mode, count, instances)
        gl.drawArraysInstanced(mode, first, count, instances)
    }
    override fun drawElementsInstanced(mode: Int, count: Int, type: Int, offsetBytes: Int, instances: Int) {
        draw(mode, count, instances)
        gl.drawElementsInstanced(mode, count, type, offsetBytes, instances)
    }
    private fun draw(mode: Int, count: Int, instances: Int) {
        check(mode == GL.TRIANGLES)
        draws++
        triangles += count / 3L * instances
    }
}
