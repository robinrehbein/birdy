package de.robinrehbein.birdy.perf

import de.robinrehbein.birdy.engine.gl.HeadlessEglContext
import de.robinrehbein.birdy.engine.gl.LwjglGl
import de.robinrehbein.birdy.game.UiState
import java.io.File
import java.lang.reflect.Modifier
import kotlin.test.Test

/**
 * What one frame costs on the CPU side: allocations, GL calls and time per frame part. Writes
 * `native/shared/build/perf/frame-cost.txt`. HotSpot removes some short-lived objects that ART
 * keeps; switch that off to see what a phone allocates:
 *
 * `JAVA_TOOL_OPTIONS="-XX:-DoEscapeAnalysis" ./gradlew :shared:desktopTest --tests '*FrameCostTest*' --rerun`
 */
class FrameCostTest {
    @Test
    fun lateGameFrame() {
        // Bytes and time without a driver, then the same run again on real GL for the call counts.
        val cost = FrameProbe(NullGl()).apply { repeat(FRAMES) { frame() } }
        val calls = HeadlessEglContext().use { CountingGl(LwjglGl()).also { gl -> FrameProbe(gl).apply { repeat(FRAMES) { frame() } } } }
        report(cost, calls)
    }

    private fun report(probe: FrameProbe, gl: CountingGl) {
        val n = probe.measuredFrames
        val text = buildString {
            appendLine("late-game run, $n frames, score ${probe.game.sim.state.score}, per frame:")
            for (p in Part.entries) {
                appendLine(
                    "%-22s %8d B %8.1f us   worst frame %9d B %8.1f us".format(
                        p.label, probe.meter.bytes[p.ordinal] / n, probe.meter.nanos[p.ordinal] / 1000.0 / n,
                        probe.meter.worstBytes[p.ordinal], probe.meter.worstNanos[p.ordinal] / 1000.0,
                    ),
                )
            }
            val gameThread = Part.entries.filter { it != Part.Audio }
            appendLine("%-22s %8d B %8.1f us".format("game thread", gameThread.sumOf { probe.meter.bytes[it.ordinal] } / n, gameThread.sumOf { probe.meter.nanos[it.ordinal] } / 1000.0 / n))
            for ((name, v) in gl.counters()) appendLine("%-22s %10.2f".format(name, v.toDouble() / n))
            appendLine("programs linked in the whole session: ${gl.programLinks}")
            appendLine("UiState published on ${probe.uiChanges} of $n frames; fields that changed:")
            appendLine(changedFields(probe.published).entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value}" })
        }
        println(text)
        File("build/perf").apply { mkdirs() }.resolve("frame-cost.txt").writeText(text)
    }

    private fun changedFields(states: List<UiState>): Map<String, Int> {
        val fields = UiState::class.java.declaredFields.filter { !Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        val count = HashMap<String, Int>()
        for ((a, b) in states.zipWithNext()) for (f in fields) if (f.get(a) != f.get(b)) count[f.name] = (count[f.name] ?: 0) + 1
        return count
    }

    private companion object {
        const val FRAMES = 1800
    }
}
