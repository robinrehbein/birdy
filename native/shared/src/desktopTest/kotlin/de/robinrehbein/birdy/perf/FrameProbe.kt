package de.robinrehbein.birdy.perf

import de.robinrehbein.birdy.audio.AudioOut
import de.robinrehbein.birdy.audio.SynthAudio
import de.robinrehbein.birdy.engine.RenderBackend
import de.robinrehbein.birdy.engine.RenderTarget
import de.robinrehbein.birdy.engine.gl.GL
import de.robinrehbein.birdy.engine.gl.GlApi
import de.robinrehbein.birdy.engine.gl.GlRenderTarget
import de.robinrehbein.birdy.engine.gl.GlRenderer
import de.robinrehbein.birdy.engine.scene.PerspectiveCamera
import de.robinrehbein.birdy.engine.scene.Scene
import de.robinrehbein.birdy.game.BirdyGame
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.game.bot.Bot
import de.robinrehbein.birdy.game.bot.BotSkill
import de.robinrehbein.birdy.game.loop.GameViews
import de.robinrehbein.birdy.meta.LocalProgressRepository
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.platform.FakeClock
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import de.robinrehbein.birdy.platform.NoHaptics
import de.robinrehbein.birdy.platform.PlatformServices
import de.robinrehbein.birdy.platform.StorageKeys
import de.robinrehbein.birdy.view.FrameInfo
import de.robinrehbein.birdy.view.SceneView
import de.robinrehbein.birdy.view.bird.BirdView
import de.robinrehbein.birdy.view.fx.FxView
import de.robinrehbein.birdy.view.thumb.ThumbnailRenderer
import de.robinrehbein.birdy.view.world.WorldView
import java.lang.management.ManagementFactory
import kotlin.random.Random

/** The parts a frame is split into; everything but [Audio] runs on the game thread. */
internal enum class Part(val label: String) {
    Sim("sim, input, events"), World("world view"), Bird("bird view"), Fx("fx view"), Camera("camera"),
    Render("renderer"), Publish("UiState"), Audio("audio synth"),
}

/** Bytes allocated by the calling thread and CPU time, accumulated per [Part]. */
internal class PartMeter {
    private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    val bytes = LongArray(Part.entries.size)
    val nanos = LongArray(Part.entries.size)
    /** The most expensive single frame per part: hitches that an average hides. */
    val worstBytes = LongArray(Part.entries.size)
    val worstNanos = LongArray(Part.entries.size)
    private var lastBytes = 0L
    private var lastNanos = 0L

    fun start() {
        lastBytes = threads.currentThreadAllocatedBytes
        lastNanos = System.nanoTime()
    }

    /** Books everything since the previous mark on [part]. */
    fun mark(part: Part) {
        val t = System.nanoTime()
        val b = threads.currentThreadAllocatedBytes
        val i = part.ordinal
        bytes[i] += b - lastBytes
        nanos[i] += t - lastNanos
        worstBytes[i] = maxOf(worstBytes[i], b - lastBytes)
        worstNanos[i] = maxOf(worstNanos[i], t - lastNanos)
        start()
    }

    fun reset() {
        bytes.fill(0)
        nanos.fill(0)
        worstBytes.fill(0)
        worstNanos.fill(0)
    }
}

/**
 * The real game (all views, renderer, synth) flown by the pro bot through a late-game run: seeded,
 * fixed 60 fps clock, one of each power-up on a schedule. [frame] measures one frame.
 */
internal class FrameProbe(private val gl: GlApi, private val startRow: Int = 60, savedQuality: Int = 0) {
    val meter = PartMeter()
    private val renderer = GlRenderer(gl)
    private val target: RenderTarget

    private val audioOut = object : AudioOut {
        override val sampleRate = 48_000
        var render: ((FloatArray, Int) -> Unit)? = null
        override fun start(render: (buffer: FloatArray, frames: Int) -> Unit) { this.render = render }
        override fun setPaused(paused: Boolean) = Unit
        override fun stop() = Unit
    }
    private val audioBuffer = FloatArray(audioOut.sampleRate / FPS)

    val game: BirdyGame
    private val bot = Bot(BotSkill.PRO, hop = Tuning.SWITCH_HOP, rng = Random(SEED + 9))
    private var clockNanos = 1_000_000_000L
    private var frames = 0

    private var linksAtStart = 0
    /** Shaders linked after the first two seconds of the session. */
    val lateLinks: Int get() = (gl as CountingGl).programLinks - linksAtStart

    /** Frames on which a new [UiState] was published. */
    var uiChanges = 0
        private set
    var measuredFrames = 0
        private set
    /** The published snapshots, in order. */
    val published = ArrayList<UiState>()

    init {
        renderer.onContextCreated()
        target = renderer.createRenderTarget(WIDTH, HEIGHT, 0)
        // The game draws to the window surface; a surfaceless context has none.
        renderer.defaultFramebuffer = (target as GlRenderTarget).drawFbo
        val store = MemoryKeyValueStore(
            mapOf(StorageKeys.PROGRESS to SAVE, StorageKeys.LANG to "de", StorageKeys.MIGRATED to "1", StorageKeys.QUALITY to "$savedQuality"),
        )
        val clock = FakeClock(millis = 1_790_000_000_000L, day = LocalDay(2026, 9, 28))
        val services = PlatformServices(store, clock, NoHaptics, audioOut, ads = null, billing = null, deviceLanguage = "de-DE")
        val world = WorldView(Random(SEED))
        val bird = BirdView()
        val fx = FxView(bird, Random(SEED + 1))
        var audioMillis = 0.0
        game = BirdyGame(
            services, MeteredRenderer(renderer), LocalProgressRepository(store, clock), TableStrings(store, "de-DE"),
            SynthAudio(audioOut, store, Random(SEED + 4), nowMillis = { audioMillis += 1; audioMillis }),
            Random(SEED + 2), MeteredViews(world, bird, fx), Random(SEED + 3),
        )
        game.displayDensity = 1.0
        game.onSurfaceChanged(WIDTH, HEIGHT)
        send(UiCommand.Play)
        send(UiCommand.Touch(0.5f, 0.6f))
        send(UiCommand.TouchUp)
        check(game.sim.state.mode == GameMode.Playing)
        game.sim.debug.setGod(true)
        // Late game: full speed, narrow gaps, moving and wandering rows from here on.
        game.sim.state.score = startRow
        game.sim.debug.jumpToZone(startRow / Tuning.ZONE_ROWS)
        repeat(LOADING) { frame() }
        val loaded = (gl as? CountingGl)?.programLinks ?: 0
        repeat(WARMUP - LOADING) { frame() }
        linksAtStart = loaded
        meter.reset()
        (gl as? CountingGl)?.reset()
        published.clear()
        uiChanges = 0
        measuredFrames = 0
    }

    private fun send(command: UiCommand) {
        game.post(command)
        game.flush()
    }

    fun frame() {
        play()
        clockNanos += 1_000_000_000L / FPS
        val before = game.ui.value
        meter.start()
        game.frame(clockNanos)
        meter.mark(Part.Publish)
        audioOut.render?.invoke(audioBuffer, audioBuffer.size)
        meter.mark(Part.Audio)
        val now = game.ui.value
        if (now !== before) {
            uiChanges++
            published += now
        }
        measuredFrames++
        check(gl.getError() == GL.NO_ERROR)
    }

    /** Shaders linked when the adaptive quality turns the shadows off (its last step). */
    fun linksWithoutShadows(): Int {
        val before = lateLinks
        renderer.shadowsEnabled = false
        frame()
        return lateLinks - before
    }

    /** The bot's taps as the touches a player would make, and the power-up schedule. */
    private fun play() {
        val s = game.sim.state
        frames++
        if (frames % POWER_EVERY == 0) game.sim.activatePower(PowerType.entries[frames / POWER_EVERY % PowerType.entries.size])
        val lane = bot.decide(1.0 / FPS, s, game.sim.gates) ?: return
        game.post(UiCommand.Touch(0.5f, 0.6f))
        if (lane != s.lane) game.post(UiCommand.Swipe(lane - s.lane))
        game.post(UiCommand.TouchUp)
    }

    private inner class Mark(private val part: Part) : SceneView {
        override fun attach(scene: Scene) = Unit
        override fun update(frame: FrameInfo) = meter.mark(part)
    }

    private inner class MeteredViews(world: WorldView, bird: BirdView, fx: FxView) :
        GameViews(world, bird, fx, ThumbnailRenderer(renderer)) {
        override val layers = listOf(Mark(Part.Sim), world, Mark(Part.World), bird, Mark(Part.Bird), fx, Mark(Part.Fx))
    }

    private inner class MeteredRenderer(private val inner: RenderBackend) : RenderBackend by inner {
        override fun render(scene: Scene, camera: PerspectiveCamera, target: RenderTarget?) {
            meter.mark(Part.Camera)
            inner.render(scene, camera, target)
            meter.mark(Part.Render)
        }
    }

    companion object {
        const val FPS = 60
        const val SEED = 4242
        /** A phone's aspect ratio at a tenth of its resolution: culling is the same, llvmpipe is fast. */
        const val WIDTH = 108
        const val HEIGHT = 240
        const val LOADING = 2 * FPS
        const val WARMUP = 600
        const val POWER_EVERY = 660
        /** Record at 85: the golden gate comes up during the measurement. */
        private const val SAVE = """{"coins":2400,"best":85,"runs":26,"tutorialDone":true,"achieved":["score10","score25","unlock5"],""" +
            """"items":{"skin":["sunny"],"hat":["none","party"],"eyes":["normal","shades"],"trail":["none","sparkle"]},""" +
            """"equip":{"skin":"sunny","hat":"party","eyes":"shades","trail":"sparkle"}}"""
    }
}
