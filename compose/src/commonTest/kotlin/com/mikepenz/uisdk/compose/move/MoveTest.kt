package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.IgnoreWithoutCaretKeys
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.move.MoveBounds
import com.mikepenz.uisdk.core.move.MoveKeys
import com.mikepenz.uisdk.core.move.ResizeBox
import com.mikepenz.uisdk.core.move.ResizeEdge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MoveTest {
    @Test
    fun aFocusedDividerCanMoveWithPlainArrows() = runComposeUiTest {
        lateinit var handle: MoveHandle
        val said = mutableListOf<String>()
        val passed = mutableListOf<Key>()
        setContent {
            val h = rememberMove(
                defaultValue = mapOf("d" to Offset(100f, 0f)),
                bounds = { MoveBounds(0.0, 0.0, 300.0, 0.0) },
                step = 5.0,
                label = { "Divider" },
                announce = { said += it },
            )
            handle = h
            Box(Modifier.fillMaxSize().onKeyEvent { if (it.type == KeyEventType.KeyDown) passed += it.key; false }) {
                Box(Modifier.movable(h, "d", keys = MoveKeys.Arrows).testTag("d").size(120.dp, 50.dp))
            }
        }
        onNodeWithTag("d").requestFocus()
        press(Key.DirectionRight)
        press(Key.DirectionRight, shift = true)
        assertEquals(Offset(155f, 0f), handle.positions.getValue("d"))
        assertEquals(listOf("Divider moved to 105, 0.", "Divider moved to 155, 0."), said)
        assertEquals(listOf(Key.ShiftLeft), passed)
        passed.clear()
        press(Key.DirectionDown)
        press(Key.DirectionLeft, alt = true)
        assertEquals(Offset(155f, 0f), handle.positions.getValue("d"))
        assertTrue(Key.DirectionDown in passed && Key.DirectionLeft in passed, "$passed")
    }

    @Test
    @IgnoreWithoutCaretKeys
    fun aFieldInsideAMovableKeepsItsArrows() = runComposeUiTest {
        lateinit var handle: MoveHandle
        val text = TextFieldState("ab")
        setContent {
            val h = rememberMove(defaultValue = mapOf("d" to Offset(100f, 0f)), bounds = { MoveBounds(0.0, 0.0, 300.0, 0.0) })
            handle = h
            Box(Modifier.movable(h, "d", keys = MoveKeys.Arrows).size(120.dp, 50.dp)) {
                BasicTextField(text, Modifier.testTag("field").size(80.dp, 20.dp))
            }
        }
        onNodeWithTag("field").requestFocus()
        press(Key.DirectionLeft)
        assertEquals(Offset(100f, 0f), handle.positions.getValue("d"))
    }

    @Test
    fun draggingMovesTheItemWithThePointerAndCommitsOnDrop() = runComposeUiTest {
        lateinit var handle: MoveHandle
        val log = mutableListOf<String>()
        setContent {
            val h = rememberMove(defaultValue = mapOf("a" to Offset(20f, 20f)), onValueChange = { p, d -> log += "${d.reason.id}:${p.getValue("a")}" })
            handle = h
            PopupHost(Modifier.fillMaxSize()) { Box(Modifier.movable(h, "a").testTag("a").size(50.dp)) }
        }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(10f, 5f)); moveBy(Offset(30f, 25f)) }
        waitForIdle()
        assertEquals(Offset(60f, 50f), handle.positionOf("a"), "the draft follows the pointer")
        assertEquals(Offset(20f, 20f), handle.positions.getValue("a"))
        assertEquals(60f, onNodeWithTag("a").fetchSemanticsNode().boundsInRoot.left)
        assertTrue(log.isEmpty())
        onNodeWithTag("a").performMouseInput { release() }
        waitForIdle()
        assertEquals(listOf("drag:Offset(60.0, 50.0)"), log)
        assertEquals(Offset(60f, 50f), handle.positions.getValue("a"))
    }

    /** A grid snaps drops; the arrows follow it unless given a distance of their own. */
    @Test
    fun aGridSnapsADropAndSetsTheArrowDistance() = runComposeUiTest {
        lateinit var handle: MoveHandle
        setContent {
            val h = rememberMove(defaultValue = mapOf("a" to Offset(0f, 0f)), grid = 16.0)
            handle = h
            PopupHost(Modifier.fillMaxSize()) { Box(Modifier.movable(h, "a").testTag("a").size(50.dp)) }
        }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(10f, 10f)); moveBy(Offset(10f, 10f)); release() }
        waitForIdle()
        assertEquals(Offset(16f, 16f), handle.positions.getValue("a"))
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionRight, alt = true)
        assertEquals(Offset(32f, 16f), handle.positions.getValue("a"))
    }

    /** A box is snapped to its grid on drop, not to the arrow distance. */
    @Test
    fun theArrowStepDoesNotSnapAResize() = runComposeUiTest {
        lateinit var binding: ResizeHandle
        setContent {
            val b = rememberResize(defaultValue = mapOf("r" to ResizeBox(0.0, 0.0, 100.0, 80.0)), step = 16.0)
            binding = b
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.resizable(b, "r").testTag("r")) {
                    Box(Modifier.align(Alignment.BottomEnd).testTag("se").size(12.dp).resizeHandle(b, "r", ResizeEdge.SE))
                }
            }
        }
        onNodeWithTag("se").performMouseInput { moveTo(center); press(); moveBy(Offset(10f, 10f)); moveBy(Offset(10f, 10f)); release() }
        waitForIdle()
        assertEquals(ResizeBox(0.0, 0.0, 120.0, 100.0), binding.box("r"))
        onNodeWithTag("se").requestFocus()
        press(Key.DirectionRight)
        assertEquals(136.0, binding.box("r")!!.width)
    }

    /** The arrow distance is not the grid: a drag of 20 with arrows of 16 ends at 20. */
    @Test
    fun theArrowStepDoesNotSnapADrop() = runComposeUiTest {
        lateinit var handle: MoveHandle
        setContent {
            val h = rememberMove(defaultValue = mapOf("a" to Offset(0f, 0f)), step = 16.0)
            handle = h
            PopupHost(Modifier.fillMaxSize()) { Box(Modifier.movable(h, "a").testTag("a").size(50.dp)) }
        }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(10f, 10f)); moveBy(Offset(10f, 10f)); release() }
        waitForIdle()
        assertEquals(Offset(20f, 20f), handle.positions.getValue("a"))
    }

    @Test
    fun escapeDuringADragPutsTheItemBack() = runComposeUiTest {
        lateinit var handle: MoveHandle
        val log = mutableListOf<String>()
        setContent {
            val h = rememberMove(defaultValue = mapOf("a" to Offset(20f, 20f)), onValueChange = { _, d -> log += d.reason.id })
            handle = h
            PopupHost(Modifier.fillMaxSize()) { Box(Modifier.movable(h, "a").testTag("a").size(50.dp)) }
        }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(40f, 40f)) }
        waitForIdle()
        onNodeWithTag("a").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(Offset(20f, 20f), handle.positionOf("a"))
        onNodeWithTag("a").performMouseInput { release() }
        waitForIdle()
        assertTrue(log.isEmpty())
    }

    @Test
    fun altArrowsNudgeByAStepAndShiftByTheLargeStepWithinBounds() = runComposeUiTest {
        lateinit var handle: MoveHandle
        val log = mutableListOf<String>()
        setContent {
            val h = rememberMove(
                defaultValue = mapOf("a" to Offset(20f, 20f)),
                step = 2.0,
                bounds = { MoveBounds(0.0, 0.0, 30.0, 100.0) },
                onValueChange = { _, d -> log += d.reason.id },
            )
            handle = h
            PopupHost(Modifier.fillMaxSize()) { Box(Modifier.movable(h, "a").testTag("a").size(50.dp)) }
        }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput { keyDown(Key.AltLeft); pressKey(Key.DirectionRight); keyUp(Key.AltLeft) }
        waitForIdle()
        assertEquals(Offset(22f, 20f), handle.positionOf("a"))
        onNodeWithTag("a").performKeyInput { keyDown(Key.AltLeft); keyDown(Key.ShiftLeft); pressKey(Key.DirectionRight); keyUp(Key.ShiftLeft); keyUp(Key.AltLeft) }
        waitForIdle()
        assertEquals(Offset(30f, 20f), handle.positionOf("a"), "large step clamps to the bounds")
        onNodeWithTag("a").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(Offset(30f, 20f), handle.positionOf("a"), "plain arrows are left to the app")
        assertEquals(listOf("move-key", "move-key"), log)
    }

    @Test
    fun resizingFromTheCornerHandleChangesTheBoxAndTheBodyMovesIt() = runComposeUiTest {
        lateinit var binding: ResizeHandle
        val log = mutableListOf<String>()
        setContent {
            val b = rememberResize(
                defaultValue = mapOf("r" to ResizeBox(50.0, 50.0, 100.0, 80.0)),
                min = { com.mikepenz.uisdk.core.geometry.Size(40.0, 40.0) },
                onValueChange = { boxes, d -> log += "${d.reason.id}:${boxes.getValue("r").width}x${boxes.getValue("r").height}@${boxes.getValue("r").x},${boxes.getValue("r").y}" },
            )
            binding = b
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.resizable(b, "r").testTag("r")) {
                    Box(Modifier.align(Alignment.BottomEnd).testTag("se").size(12.dp).resizeHandle(b, "r", ResizeEdge.SE))
                }
            }
        }
        val before = onNodeWithTag("r").fetchSemanticsNode().boundsInRoot
        assertEquals(100f, before.width)
        onNodeWithTag("se").performMouseInput { moveTo(center); press(); moveBy(Offset(20f, 10f)); moveBy(Offset(20f, 10f)) }
        waitForIdle()
        assertEquals(140f, onNodeWithTag("r").fetchSemanticsNode().boundsInRoot.width, "the draft resizes live")
        onNodeWithTag("se").performMouseInput { release() }
        waitForIdle()
        assertEquals(listOf("drag:140.0x100.0@50.0,50.0"), log)
        // the body drags the whole box; the handle does not
        onNodeWithTag("r").performMouseInput { moveTo(Offset(20f, 20f)); press(); moveBy(Offset(15f, 5f)); moveBy(Offset(15f, 5f)); release() }
        waitForIdle()
        assertEquals("drag:140.0x100.0@80.0,60.0", log.last())
        // shrinking stops at the minimum
        assertTrue(binding.resizeBy("r", ResizeEdge.SE, -500.0, -500.0))
        assertEquals(40.0, binding.box("r")!!.width)
    }

    @Test
    fun resizeHandleKeysMoveTheEdgeByAStep() = runComposeUiTest {
        lateinit var binding: ResizeHandle
        setContent {
            val b = rememberResize(defaultValue = mapOf("r" to ResizeBox(0.0, 0.0, 100.0, 80.0)), step = 5.0)
            binding = b
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.resizable(b, "r").testTag("r")) { Box(Modifier.testTag("e").size(12.dp).resizeHandle(b, "r", ResizeEdge.E)) }
            }
        }
        onNodeWithTag("e").requestFocus()
        onNodeWithTag("e").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(105.0, binding.box("r")!!.width)
        assertNotEquals(PointerIcon.Default, com.mikepenz.uisdk.compose.move.defaultResizeCursor(ResizeEdge.SE))
        assertEquals(PointerIcon.Hand, com.mikepenz.uisdk.compose.move.defaultResizeCursor(ResizeEdge.Move))
    }

    @Test
    fun controlledMoveKeepsThePositionUntilTheOwnerAgrees() = runComposeUiTest {
        val value = mutableStateOf(mapOf("a" to Offset(0f, 0f)))
        val log = mutableListOf<String>()
        setContent {
            val h = rememberMove(value = value.value, onValueChange = { _, d -> log += d.reason.id })
            PopupHost(Modifier.fillMaxSize()) { Box(Modifier.movable(h, "a").testTag("a").size(50.dp)) }
        }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput { keyDown(Key.AltLeft); pressKey(Key.DirectionDown); keyUp(Key.AltLeft) }
        waitForIdle()
        assertEquals(listOf("move-key"), log)
        value.value = mapOf("a" to Offset(0f, 7f))
        waitForIdle()
        assertEquals(7f, onNodeWithTag("a").fetchSemanticsNode().boundsInRoot.top)
    }
}
