package de.robinrehbein.birdy.perf

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import de.robinrehbein.birdy.ui.BirdyApp
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * What the Compose overlay allocates while the HUD follows the run of [FrameProbe]: recomposition,
 * layout and drawing on the UI thread. Writes `native/shared/build/perf/overlay-cost.txt`. (Time is
 * mostly Skia's software rasteriser here, so it is not reported.)
 */
class OverlayCostTest {
    @Test
    fun hudFrame() {
        val states = FrameProbe(NullGl()).apply { repeat(WARMUP + FRAMES) { frame() } }.published
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val strings = TableStrings(MemoryKeyValueStore(), "de-DE")
        var state by mutableStateOf(states[0])
        var bytes = 0L
        ImageComposeScene(412, 915, Density(1f)) { BirdyApp(state, strings) {} }.use { scene ->
            states.forEachIndexed { i, s ->
                state = s
                val before = threads.currentThreadAllocatedBytes
                scene.render(i * 16_666_667L).close()
                if (i >= WARMUP) bytes += threads.currentThreadAllocatedBytes - before
            }
        }
        val perFrame = bytes / (states.size - WARMUP)
        val text = "Compose overlay: $perFrame B per published UiState\n"
        println(text)
        File("build/perf").apply { mkdirs() }.resolve("overlay-cost.txt").writeText(text)
        assertTrue(perFrame < MAX_BYTES, text)
    }

    private companion object {
        const val WARMUP = 200
        const val FRAMES = 600
        /** Far above the normal value: catches text laid out anew on every frame, not details. */
        const val MAX_BYTES = 200_000
    }
}
