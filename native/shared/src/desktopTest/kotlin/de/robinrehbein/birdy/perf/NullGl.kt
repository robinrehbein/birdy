package de.robinrehbein.birdy.perf

import de.robinrehbein.birdy.engine.gl.GL
import de.robinrehbein.birdy.engine.gl.GlApi

/**
 * A driver that does nothing: with it the renderer's own allocations and CPU time can be measured
 * without LWJGL's and llvmpipe's.
 */
internal class NullGl : GlApi {
    private var names = 0
    private fun name() = ++names

    override fun getError(): Int = 0
    override fun getString(name: Int): String? = null
    override fun getInteger(pname: Int): Int = 0
    override fun viewport(x: Int, y: Int, width: Int, height: Int) = Unit
    override fun clearColor(r: Float, g: Float, b: Float, a: Float) = Unit
    override fun clear(mask: Int) = Unit
    override fun enable(cap: Int) = Unit
    override fun disable(cap: Int) = Unit
    override fun depthMask(flag: Boolean) = Unit
    override fun depthFunc(func: Int) = Unit
    override fun colorMask(r: Boolean, g: Boolean, b: Boolean, a: Boolean) = Unit
    override fun blendFuncSeparate(srcRgb: Int, dstRgb: Int, srcAlpha: Int, dstAlpha: Int) = Unit
    override fun blendEquation(mode: Int) = Unit
    override fun cullFace(mode: Int) = Unit
    override fun frontFace(mode: Int) = Unit
    override fun polygonOffset(factor: Float, units: Float) = Unit
    override fun createShader(type: Int): Int = name()
    override fun shaderSource(shader: Int, source: String) = Unit
    override fun compileShader(shader: Int) = Unit
    override fun getShaderiv(shader: Int, pname: Int): Int = 1
    override fun getShaderInfoLog(shader: Int): String = ""
    override fun deleteShader(shader: Int) = Unit
    override fun createProgram(): Int = name()
    override fun attachShader(program: Int, shader: Int) = Unit
    override fun bindAttribLocation(program: Int, index: Int, name: String) = Unit
    override fun linkProgram(program: Int) = Unit
    override fun getProgramiv(program: Int, pname: Int): Int = 1
    override fun getProgramInfoLog(program: Int): String = ""
    override fun useProgram(program: Int) = Unit
    override fun deleteProgram(program: Int) = Unit
    override fun getUniformLocation(program: Int, name: String): Int = name()
    override fun getAttribLocation(program: Int, name: String): Int = 0
    override fun uniform1i(location: Int, v: Int) = Unit
    override fun uniform1f(location: Int, v: Float) = Unit
    override fun uniform2f(location: Int, x: Float, y: Float) = Unit
    override fun uniform3f(location: Int, x: Float, y: Float, z: Float) = Unit
    override fun uniform4f(location: Int, x: Float, y: Float, z: Float, w: Float) = Unit
    override fun uniform3fv(location: Int, count: Int, v: FloatArray) = Unit
    override fun uniformMatrix3fv(location: Int, count: Int, v: FloatArray) = Unit
    override fun uniformMatrix4fv(location: Int, count: Int, v: FloatArray) = Unit
    override fun genBuffer(): Int = name()
    override fun deleteBuffer(buffer: Int) = Unit
    override fun bindBuffer(target: Int, buffer: Int) = Unit
    override fun bufferData(target: Int, data: FloatArray, count: Int, usage: Int) = Unit
    override fun bufferData(target: Int, data: IntArray, count: Int, usage: Int) = Unit
    override fun bufferSubData(target: Int, offsetBytes: Int, data: FloatArray, count: Int) = Unit
    override fun genVertexArray(): Int = name()
    override fun deleteVertexArray(array: Int) = Unit
    override fun bindVertexArray(array: Int) = Unit
    override fun enableVertexAttribArray(index: Int) = Unit
    override fun disableVertexAttribArray(index: Int) = Unit
    override fun vertexAttribPointer(index: Int, size: Int, type: Int, normalized: Boolean, strideBytes: Int, offsetBytes: Int) = Unit
    override fun vertexAttribDivisor(index: Int, divisor: Int) = Unit
    override fun vertexAttrib3f(index: Int, x: Float, y: Float, z: Float) = Unit
    override fun drawArrays(mode: Int, first: Int, count: Int) = Unit
    override fun drawElements(mode: Int, count: Int, type: Int, offsetBytes: Int) = Unit
    override fun drawArraysInstanced(mode: Int, first: Int, count: Int, instances: Int) = Unit
    override fun drawElementsInstanced(mode: Int, count: Int, type: Int, offsetBytes: Int, instances: Int) = Unit
    override fun genTexture(): Int = name()
    override fun deleteTexture(texture: Int) = Unit
    override fun activeTexture(unit: Int) = Unit
    override fun bindTexture(target: Int, texture: Int) = Unit
    override fun texImage2D(target: Int, level: Int, internalFormat: Int, width: Int, height: Int, format: Int, type: Int, pixels: ByteArray?) = Unit
    override fun texParameteri(target: Int, pname: Int, param: Int) = Unit
    override fun texParameterf(target: Int, pname: Int, param: Float) = Unit
    override fun generateMipmap(target: Int) = Unit
    override fun genFramebuffer(): Int = name()
    override fun deleteFramebuffer(fb: Int) = Unit
    override fun bindFramebuffer(target: Int, fb: Int) = Unit
    override fun framebufferTexture2D(target: Int, attachment: Int, texTarget: Int, texture: Int, level: Int) = Unit
    override fun genRenderbuffer(): Int = name()
    override fun deleteRenderbuffer(rb: Int) = Unit
    override fun bindRenderbuffer(target: Int, rb: Int) = Unit
    override fun renderbufferStorage(target: Int, internalFormat: Int, width: Int, height: Int) = Unit
    override fun renderbufferStorageMultisample(target: Int, samples: Int, internalFormat: Int, width: Int, height: Int) = Unit
    override fun framebufferRenderbuffer(target: Int, attachment: Int, rbTarget: Int, rb: Int) = Unit
    override fun checkFramebufferStatus(target: Int): Int = GL.FRAMEBUFFER_COMPLETE
    override fun blitFramebuffer(srcX0: Int, srcY0: Int, srcX1: Int, srcY1: Int, dstX0: Int, dstY0: Int, dstX1: Int, dstY1: Int, mask: Int, filter: Int) = Unit
    override fun readBuffer(mode: Int) = Unit
    override fun readPixels(x: Int, y: Int, width: Int, height: Int, out: ByteArray) = Unit
}
