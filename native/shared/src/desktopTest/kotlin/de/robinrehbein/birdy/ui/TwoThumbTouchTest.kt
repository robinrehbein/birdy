package de.robinrehbein.birdy.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals

/** Fast alternating taps with two thumbs overlap: every finger landing on the canvas is a tap. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TwoThumbTouchTest {
    private val left = Offset(200f, 1500f)
    private val right = Offset(900f, 1500f)

    private fun run(steps: ImageComposeScene.() -> Unit): List<UiCommand> {
        val out = ArrayList<UiCommand>()
        val strings = TableStrings(MemoryKeyValueStore(), "en")
        ImageComposeScene(1080, 2400, Density(2.625f)) {
            BirdyApp(UiState(booted = true, mode = GameMode.Playing), strings) { out += it }
        }.use { scene ->
            scene.render(0L)
            scene.steps()
            scene.render(16_000_000L)
        }
        return out
    }

    private fun ImageComposeScene.fingers(type: PointerEventType, vararg p: Triple<Long, Offset, Boolean>) {
        sendPointerEvent(type, p.map { (id, pos, down) -> ComposeScenePointer(PointerId(id), pos, down, PointerType.Touch) })
    }

    @Test
    fun overlappingTapsAreTwoTaps() {
        val cmds = run {
            fingers(PointerEventType.Press, Triple(1L, left, true))
            fingers(PointerEventType.Press, Triple(1L, left, true), Triple(2L, right, true))
            fingers(PointerEventType.Release, Triple(1L, left, false), Triple(2L, right, true))
            fingers(PointerEventType.Release, Triple(2L, right, false))
        }
        assertEquals(2, cmds.count { it is UiCommand.Touch }, "$cmds")
        assertEquals(2, cmds.count { it == UiCommand.TouchUp }, "$cmds")
    }

    @Test
    fun restingThumbDoesNotBlockTheOther() {
        val cmds = run {
            fingers(PointerEventType.Press, Triple(1L, left, true))
            repeat(3) {
                fingers(PointerEventType.Press, Triple(1L, left, true), Triple(2L + it, right, true))
                fingers(PointerEventType.Release, Triple(1L, left, true), Triple(2L + it, right, false))
            }
            fingers(PointerEventType.Release, Triple(1L, left, false))
        }
        assertEquals(4, cmds.count { it is UiCommand.Touch }, "$cmds")
        assertEquals(UiCommand.TouchUp, cmds.last())
    }

    @Test
    fun singleSwipeIsUnchanged() {
        val cmds = run {
            fingers(PointerEventType.Press, Triple(1L, left, true))
            fingers(PointerEventType.Move, Triple(1L, right, true))
            fingers(PointerEventType.Release, Triple(1L, right, false))
        }
        assertEquals(listOf("Touch", "TouchMove", "TouchUp"), cmds.map { it::class.simpleName })
    }
}
