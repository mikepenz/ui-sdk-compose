package com.mikepenz.uisdk.compose.viewport

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.IgnoreWithoutWheelScroll
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.viewport.Viewport
import com.mikepenz.uisdk.core.viewport.ViewportOrigin
import com.mikepenz.uisdk.core.viewport.ViewportReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ViewportTest {
    private lateinit var binding: ViewportHandle

    private fun androidx.compose.ui.test.ComposeUiTest.scene() {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val b = rememberViewport()
                binding = b
                Box(Modifier.testTag("frame").size(400.dp, 300.dp).viewport(b)) {
                    Box(Modifier.testTag("surface").size(800.dp, 600.dp).viewportTransform(b))
                    Box(Modifier.testTag("item").size(40.dp).viewportItem(b, "item"))
                }
            }
        }
    }

    @Test
    fun draggingOnEmptySpacePansAndAPressOnAnItemDoesNot() = runComposeUiTest {
        scene()
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(200f, 200f)); press(); moveBy(Offset(30f, 10f)); moveBy(Offset(10f, 10f)); release() }
        waitForIdle()
        assertEquals(40.0, binding.viewport.x, 1e-6)
        assertEquals(20.0, binding.viewport.y, 1e-6)
        onNodeWithTag("item").performMouseInput { moveTo(center); press(); moveBy(Offset(50f, 50f)); release() }
        waitForIdle()
        assertEquals(40.0, binding.viewport.x, 1e-6, "the item swallowed the press")
    }

    @Test
    fun theWheelPansAndCtrlWheelZoomsTowardThePointer() = runComposeUiTest {
        scene()
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(100f, 100f)); scroll(2f) }
        waitForIdle()
        assertTrue(binding.viewport.y < 0.0, "scrolling down pans the surface up: ${binding.viewport}")
        val panned = binding.viewport
        onNodeWithTag("frame").performKeyInput { keyDown(Key.CtrlLeft) }
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(100f, 100f)); scroll(-2f) }
        onNodeWithTag("frame").performKeyInput { keyUp(Key.CtrlLeft) }
        waitForIdle()
        assertTrue(binding.viewport.zoom > 1.0, "Ctrl+wheel zooms in: ${binding.viewport}")
        assertEquals(panned.zoom, 1.0)
    }

    @Test
    fun zoomKeysAnnounceAndSemanticsCarryTheZoom() = runComposeUiTest {
        scene()
        onNodeWithTag("frame").requestFocus()
        onNodeWithTag("frame").performKeyInput { pressKey(Key.Equals) }
        waitForIdle()
        assertEquals(1.25, binding.viewport.zoom, 1e-9)
        onNodeWithTag("frame").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Zoom 125%"))
        onNodeWithTag("frame").performKeyInput { pressKey(Key.Minus) }
        onNodeWithTag("frame").performKeyInput { pressKey(Key.Minus) }
        waitForIdle()
        assertEquals(0.8, binding.viewport.zoom, 1e-9)
        onNodeWithTag("frame").performKeyInput { pressKey(Key.Zero) }
        waitForIdle()
        assertEquals(1.0, binding.viewport.zoom, 1e-9)
    }

    @Test
    fun theZoomIsSaidInTheWordsOfTheStrings() = runComposeUiTest {
        val announcements = mutableListOf<String>()
        val words = ScreenReaderStrings(zoom = { "$it Prozent" })
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides words) {
                val b = rememberViewport(announce = { announcements += it })
                binding = b
                Box(Modifier.testTag("frame").size(400.dp, 300.dp).viewport(b))
            }
        }
        onNodeWithTag("frame").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "100 Prozent"))
        onNodeWithTag("frame").requestFocus()
        onNodeWithTag("frame").performKeyInput { pressKey(Key.Equals) }
        waitForIdle()
        assertEquals(listOf("125 Prozent"), announcements)
        onNodeWithTag("frame").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "125 Prozent"))
    }

    @Test
    fun twoFingersPinchZoom() = runComposeUiTest {
        scene()
        onNodeWithTag("frame").performTouchInput {
            pinch(Offset(150f, 150f), Offset(100f, 150f), Offset(170f, 150f), Offset(220f, 150f))
        }
        waitForIdle()
        assertTrue(binding.viewport.zoom > 1.5, "pinched apart: ${binding.viewport}")
    }

    @Test
    fun fitAndRevealFromCode() = runComposeUiTest {
        scene()
        waitForIdle()
        assertTrue(binding.fit(Rect(0.0, 0.0, 800.0, 600.0)))
        assertTrue(binding.viewport.zoom < 1.0)
        assertTrue(binding.setViewport(Viewport(0.0, 0.0, 2.0)))
        assertEquals(2.0, binding.viewport.zoom)
        val visible = binding.visible()
        assertEquals(0.0, visible.left)
        assertEquals(200.0, visible.right, 1.0)
    }

    @Test
    fun aZoomRangeThatChangesAfterTheFirstCompositionApplies() = runComposeUiTest {
        var max by mutableStateOf(4.0)
        var min by mutableStateOf(0.1)
        setContent {
            val b = rememberViewport(minZoom = min, maxZoom = max)
            binding = b
            Box(Modifier.testTag("frame").size(400.dp, 300.dp).viewport(b))
        }
        waitForIdle()
        max = 1.5
        min = 1.0
        waitForIdle()
        onNodeWithTag("frame").requestFocus()
        onNodeWithTag("frame").performKeyInput { repeat(4) { pressKey(Key.Equals) } }
        waitForIdle()
        assertEquals(1.5, binding.viewport.zoom, 1e-9)
        onNodeWithTag("frame").performKeyInput { repeat(4) { pressKey(Key.Minus) } }
        waitForIdle()
        assertEquals(1.0, binding.viewport.zoom, 1e-9)
    }

    @Test
    fun whatReadsTheVisibleAreaRecomposesWhenTheFrameIsResized() = runComposeUiTest {
        var width by mutableStateOf(400.dp)
        var seen = Rect.Zero
        setContent {
            val b = rememberViewport()
            binding = b
            Box(Modifier.size(width, 300.dp).viewport(b))
            Reader { seen = b.visible() }
        }
        waitForIdle()
        assertEquals(400.0, seen.right)
        width = 300.dp
        waitForIdle()
        assertEquals(300.0, seen.right)
    }

    @Test
    fun aFramePartlyScrolledOutKeepsItsSizeAndOrigin() = runComposeUiTest {
        embedded()
        waitForIdle()
        val top = binding.toScreen(Point(0.0, 0.0)).y
        runOnIdle { page.dispatchRawDelta(100f) }
        waitForIdle()
        assertEquals(Rect(0.0, 0.0, 400.0, 300.0), binding.visible())
        assertEquals(top - 100.0, binding.toScreen(Point(0.0, 0.0)).y)
    }

    private lateinit var page: ScrollState

    private var parentDrag = Offset.Zero
    private var taps = 0
    private var frameWidth by mutableStateOf(400.dp)

    /** A surface the size of its frame, inside a parent that drags and scrolls: what an embedded graph or map asks for. */
    private fun androidx.compose.ui.test.ComposeUiTest.surfaceInAPage() {
        setContent {
            val b = rememberViewport(minZoom = 1.0, origin = ViewportOrigin.Center, coverFrame = true, wheelPans = false, dragAtRest = false)
            binding = b
            page = rememberScrollState()
            Box(
                Modifier.pointerInput(Unit) {
                    detectDragGestures { change, amount ->
                        change.consume()
                        parentDrag += amount
                    }
                },
            ) {
                Column(Modifier.size(600.dp, 400.dp).verticalScroll(page)) {
                    Box(Modifier.testTag("frame").size(frameWidth, 300.dp).viewport(b)) {
                        Box(
                            Modifier.testTag("surface").fillMaxSize().viewportTransform(b).pointerInput(Unit) { detectTapGestures { taps++ } },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.testTag("middle").size(10.dp))
                        }
                    }
                    Box(Modifier.size(400.dp, 2000.dp))
                }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.mouseDrag(by: Offset) {
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(200f, 150f)); press(); moveBy(by / 2f); moveBy(by / 2f); release(); exit() }
        waitForIdle()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.fingerDrag(by: Offset) {
        onNodeWithTag("frame").performTouchInput { down(Offset(200f, 150f)); moveBy(by / 2f); moveBy(by / 2f); up() }
        waitForIdle()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.zoomIn() {
        onNodeWithTag("frame").requestFocus()
        onNodeWithTag("frame").performKeyInput { pressKey(Key.Equals) }
        waitForIdle()
    }

    @Test
    fun atRestAOnePointerDragIsTheParentsWhateverPointsAndAboveRestItPans() = runComposeUiTest {
        surfaceInAPage()
        mouseDrag(Offset(80f, 0f))
        assertEquals(Viewport(), binding.viewport)
        assertTrue(parentDrag.x > 0f, "the parent got the mouse drag: $parentDrag")

        parentDrag = Offset.Zero
        fingerDrag(Offset(80f, 0f))
        assertEquals(Viewport(), binding.viewport)
        assertTrue(parentDrag.x > 0f, "the parent got the finger drag: $parentDrag")

        zoomIn()
        parentDrag = Offset.Zero
        mouseDrag(Offset(40f, 20f))
        assertEquals(Viewport(40.0, 20.0, 1.25), binding.viewport)
        // Down and to the left, which the page would scroll with if the finger were its own.
        fingerDrag(Offset(-40f, -20f))
        assertEquals(Viewport(0.0, 0.0, 1.25), binding.viewport)
        assertEquals(Offset.Zero, parentDrag)
        assertEquals(0, page.value)
    }

    @Test
    fun aboveRestAPressThatStaysWithinTheSlopIsATapOfTheContent() = runComposeUiTest {
        surfaceInAPage()
        zoomIn()
        fingerDrag(Offset(6f, 4f))
        assertEquals(1, taps)
        assertEquals(Viewport(zoom = 1.25), binding.viewport)
        fingerDrag(Offset(40f, 0f))
        assertEquals(1, taps, "a drag is not a tap")
        assertEquals(40.0, binding.viewport.x, 1e-6)
    }

    @Test
    fun thePanStopsWhereTheSurfaceWouldUncoverTheFrame() = runComposeUiTest {
        surfaceInAPage()
        zoomIn()
        mouseDrag(Offset(180f, 130f))
        assertEquals(Viewport(50.0, 37.5, 1.25), binding.viewport)
    }

    @Test
    fun aCenteredSurfaceStaysInTheMiddleThroughZoomAndResize() = runComposeUiTest {
        surfaceInAPage()
        fun offCenter(): Offset =
            onNodeWithTag("middle").fetchSemanticsNode().boundsInRoot.center - onNodeWithTag("frame").fetchSemanticsNode().boundsInRoot.center
        waitForIdle()
        zoomIn()
        assertEquals(Offset.Zero, offCenter())
        assertEquals(Point(0.0, 0.0), binding.toCanvas(200.0, 150.0))
        frameWidth = 600.dp
        waitForIdle()
        assertEquals(Offset.Zero, offCenter())
        assertEquals(Rect(-240.0, -120.0, 240.0, 120.0), binding.visible())
        assertEquals(Point(0.0, 0.0), binding.toCanvas(300.0, 150.0))
    }

    @Test
    fun resizingTheFrameMovesThePanBackInRangeAndAsksTheOwner() = runComposeUiTest {
        var value by mutableStateOf(Viewport(200.0, 0.0, 2.0))
        val asked = mutableListOf<ViewportReason>()
        setContent {
            val b = rememberViewport(
                value = value,
                onValueChange = { next, details -> next.also { value = it; asked += details.reason } },
                coverFrame = true,
                origin = ViewportOrigin.Center,
            )
            binding = b
            Box(Modifier.size(frameWidth, 300.dp).viewport(b))
        }
        waitForIdle()
        assertEquals(emptyList(), asked)
        frameWidth = 200.dp
        waitForIdle()
        assertEquals(Viewport(100.0, 0.0, 2.0), value)
        assertEquals(Viewport(100.0, 0.0, 2.0), binding.viewport)
        assertEquals(listOf(ViewportReason.Resize), asked)
    }

    @IgnoreWithoutWheelScroll
    @Test
    fun aPlainWheelAlwaysScrollsThePageAndControlZoomsTowardThePointer() = runComposeUiTest {
        surfaceInAPage()
        onNodeWithTag("frame").requestFocus()
        fun controlWheel(notches: Float) {
            onNodeWithTag("frame").performKeyInput { keyDown(Key.CtrlLeft) }
            onNodeWithTag("frame").performMouseInput { moveTo(Offset(300f, 100f)); scroll(notches) }
            onNodeWithTag("frame").performKeyInput { keyUp(Key.CtrlLeft) }
            waitForIdle()
        }
        // Zooming out at the smallest zoom changes nothing, and still does not scroll the page.
        controlWheel(1f)
        assertEquals(Viewport(), binding.viewport)
        assertEquals(0, page.value)

        val anchored = binding.toCanvas(300.0, 100.0)
        controlWheel(-1f)
        assertTrue(binding.viewport.zoom > 1.0, "Ctrl+wheel zooms: ${binding.viewport}")
        assertEquals(anchored.x, binding.toCanvas(300.0, 100.0).x, 1e-3)
        assertEquals(anchored.y, binding.toCanvas(300.0, 100.0).y, 1e-3)
        assertEquals(0, page.value)

        val zoomed = binding.viewport
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(100f, 100f)); scroll(1f) }
        waitForIdle()
        assertTrue(page.value > 0, "the page scrolls, zoomed in too")
        assertEquals(zoomed, binding.viewport)
    }

    @Test
    fun twoFingersAreTheViewportsEvenOnceThePageHasTheFirst() = runComposeUiTest {
        surfaceInAPage()
        onNodeWithTag("frame").performTouchInput {
            down(0, Offset(200f, 250f))
            moveBy(0, Offset(0f, -60f))
            moveBy(0, Offset(0f, -60f))
        }
        waitForIdle()
        val scrolled = page.value
        assertTrue(scrolled > 0, "the first finger scrolls the page")
        // The second lands inside what is left of the frame after the scroll.
        onNodeWithTag("frame").performTouchInput {
            down(1, Offset(200f, 150f))
            repeat(4) { moveBy(1, Offset(0f, 20f)) }
            up(1)
            up(0)
        }
        waitForIdle()
        assertTrue(binding.viewport.zoom > 1.0, "pinched: ${binding.viewport}")
        assertEquals(scrolled, page.value)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.embedded() {
        setContent {
            val b = rememberViewport()
            binding = b
            page = rememberScrollState()
            Column(Modifier.size(400.dp, 400.dp).verticalScroll(page)) {
                Box(Modifier.testTag("frame").size(400.dp, 300.dp).viewport(b, passAtRest = true))
                Box(Modifier.testTag("below").size(400.dp, 2000.dp))
            }
        }
    }

    @IgnoreWithoutWheelScroll
    @Test
    fun atRestAPassingFrameLeavesTheWheelToThePageAndTakesItOnceZoomed() = runComposeUiTest {
        embedded()
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(100f, 100f)); scroll(1f) }
        waitForIdle()
        assertTrue(page.value > 0, "the page scrolls")
        assertEquals(Viewport(), binding.viewport)

        runOnIdle { page.dispatchRawDelta(-10_000f) }
        onNodeWithTag("frame").requestFocus()
        onNodeWithTag("frame").performKeyInput { keyDown(Key.CtrlLeft) }
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(100f, 100f)); scroll(-2f) }
        onNodeWithTag("frame").performKeyInput { keyUp(Key.CtrlLeft) }
        waitForIdle()
        assertTrue(binding.viewport.zoom > 1.0, "Ctrl+wheel still zooms: ${binding.viewport}")
        assertEquals(0, page.value)

        val zoomed = binding.viewport
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(100f, 100f)); scroll(1f) }
        waitForIdle()
        assertTrue(binding.viewport.y < zoomed.y, "zoomed in, the wheel pans")
        assertEquals(0, page.value)

        // Back at 100% the frame passes again, wherever it was panned to.
        onNodeWithTag("frame").performKeyInput { pressKey(Key.Zero) }
        waitForIdle()
        val rest = binding.viewport
        onNodeWithTag("frame").performMouseInput { moveTo(Offset(100f, 100f)); scroll(1f) }
        waitForIdle()
        assertEquals(rest, binding.viewport)
        assertTrue(page.value > 0)
    }

    @Test
    fun atRestAPassingFrameLeavesAFingerDragToThePageAndKeepsMouseDragAndPinch() = runComposeUiTest {
        embedded()
        onNodeWithTag("frame").performTouchInput { swipeUp(startY = 250f, endY = 50f) }
        waitForIdle()
        assertTrue(page.value > 0, "the page scrolls")
        assertEquals(Viewport(), binding.viewport)
        runOnIdle { page.dispatchRawDelta(-10_000f) }

        // A mouse drag does not scroll Compose content, so the frame keeps it: it takes nothing from the page.
        onNodeWithTag("below").performMouseInput { moveTo(Offset(200f, 90f)); press(); moveBy(Offset(0f, -30f)); moveBy(Offset(0f, -30f)); release(); exit() }
        waitForIdle()
        assertEquals(0, page.value)

        onNodeWithTag("frame").performMouseInput { moveTo(Offset(200f, 100f)); press(); moveBy(Offset(30f, 10f)); moveBy(Offset(10f, 10f)); release(); exit() }
        waitForIdle()
        assertEquals(40.0, binding.viewport.x, 1e-6, "a mouse drag still pans")
        assertEquals(0, page.value)

        onNodeWithTag("frame").performTouchInput { pinch(Offset(150f, 150f), Offset(100f, 150f), Offset(250f, 150f), Offset(300f, 150f)) }
        waitForIdle()
        assertTrue(binding.viewport.zoom > 1.0, "pinch still zooms: ${binding.viewport}")
        assertEquals(0, page.value)

        val zoomed = binding.viewport
        onNodeWithTag("frame").performTouchInput { down(Offset(200f, 200f)); moveBy(Offset(0f, -60f)); moveBy(Offset(0f, -60f)); up() }
        waitForIdle()
        assertTrue(binding.viewport.y < zoomed.y, "zoomed in, a finger pans")
        assertEquals(0, page.value)
    }
}

@Composable
private fun Reader(read: () -> Unit) {
    read()
}
