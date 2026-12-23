package de.robinrehbein.birdy.engine.gl

/** A linked program with its uniforms. */
internal class GlProgram(
    private val gl: GlApi,
    vertexSource: String,
    fragmentSource: String,
    extraAttributes: List<String>,
) {
    val id: Int
    private val slots = HashMap<String, UniformSlot>()

    /** Pass stamp of the last per-pass uniform upload (camera, lights, fog, shadow). */
    var passStamp = -1

    init {
        val vs = compile(GL.VERTEX_SHADER, vertexSource)
        val fs = try {
            compile(GL.FRAGMENT_SHADER, fragmentSource)
        } catch (e: IllegalStateException) {
            gl.deleteShader(vs)
            throw e
        }
        id = gl.createProgram()
        gl.attachShader(id, vs)
        gl.attachShader(id, fs)
        extraAttributes.forEachIndexed { i, name -> gl.bindAttribLocation(id, Attr.FIRST_EXTRA + i, name) }
        gl.linkProgram(id)
        gl.deleteShader(vs)
        gl.deleteShader(fs)
        if (gl.getProgramiv(id, GL.LINK_STATUS) == 0) {
            val log = gl.getProgramInfoLog(id)
            gl.deleteProgram(id)
            error("GL program link failed: $log")
        }
    }

    private fun compile(type: Int, source: String): Int {
        val sh = gl.createShader(type)
        gl.shaderSource(sh, source)
        gl.compileShader(sh)
        if (gl.getShaderiv(sh, GL.COMPILE_STATUS) == 0) {
            val log = gl.getShaderInfoLog(sh)
            gl.deleteShader(sh)
            val numbered = source.lines().mapIndexed { i, l -> "${i + 1}: $l" }.joinToString("\n")
            error("GL shader compile failed: $log\n$numbered")
        }
        return sh
    }

    fun uniform(name: String): UniformSlot = slots.getOrPut(name) { UniformSlot(gl, gl.getUniformLocation(id, name)) }

    // The built-in uniforms of ShaderLib, resolved once so that draws need no lookups by name.
    val modelMatrix = uniform("modelMatrix")
    val viewMatrix = uniform("viewMatrix")
    val projectionMatrix = uniform("projectionMatrix")
    val modelViewMatrix = uniform("modelViewMatrix")
    val normalMatrix = uniform("normalMatrix")
    val cameraPosition = uniform("cameraPosition")
    val lightViewProjection = uniform("lightViewProjection")
    val diffuse = uniform("diffuse")
    val opacity = uniform("opacity")
    val emissive = uniform("emissive")
    val roughness = uniform("roughness")
    val metalness = uniform("metalness")
    val map = uniform("map")
    val uvTransform = uniform("uvTransform")
    val hemiSkyColor = uniform("hemiSkyColor")
    val hemiGroundColor = uniform("hemiGroundColor")
    val hemiDirection = uniform("hemiDirection")
    val sunColor = uniform("sunColor")
    val sunDirection = uniform("sunDirection")
    val fogColor = uniform("fogColor")
    val fogNear = uniform("fogNear")
    val fogFar = uniform("fogFar")
    val dfgLUT = uniform("dfgLUT")
    val receiveShadow = uniform("receiveShadow")
    val shadowMap = uniform("shadowMap")
    val shadowMatrix = uniform("shadowMatrix")
    val shadowMapSize = uniform("shadowMapSize")
    val shadowBias = uniform("shadowBias")
    val shadowNormalBias = uniform("shadowNormalBias")
    val shadowRadius = uniform("shadowRadius")
    val shadowIntensity = uniform("shadowIntensity")

    fun dispose() = gl.deleteProgram(id)
}
