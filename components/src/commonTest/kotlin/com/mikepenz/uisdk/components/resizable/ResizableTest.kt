package com.mikepenz.uisdk.components.resizable

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ResizableTest {
    private fun pct(v: Double) = UiSize.Fraction((v) / 100)

    // 400 wide group, one 4 wide handle: the panels share 396.
    @Composable
    private fun ResizableScope.TwoPanels(
        aMin: UiSize? = null,
        aMax: UiSize? = null,
        aCollapsible: Boolean = false,
        collapsedSize: UiSize = pct(0.0),
        horizontal: Boolean = true,
        handleDisabled: Boolean = false,
    ) {
        ResizablePanel(id = "a", defaultSize = pct(50.0), minSize = aMin, maxSize = aMax, collapsible = aCollapsible, collapsedSize = collapsedSize, modifier = Modifier.testTag("panel-a")) { Box(Modifier.fillMaxSize()) }
        ResizableHandle(
            (if (horizontal) Modifier.width(4.dp) else Modifier.height(4.dp)).testTag("handle"),
            disabled = handleDisabled,
            label = "Resize a",
        )
        ResizablePanel(id = "b", modifier = Modifier.testTag("panel-b")) { Box(Modifier.fillMaxSize()) }
    }

    private fun ComposeUiTest.layoutNow(api: com.mikepenz.uisdk.core.change.Controller<ResizableApi>): List<Double> = api.target!!.layout

    private fun near(expected: Double, actual: Double, tolerance: Double = 0.2) = assertTrue(abs(expected - actual) <= tolerance, "expected $expected but was $actual")

    private fun nearAll(expected: List<Double>, actual: List<Double>, tolerance: Double = 0.2) {
        assertEquals(expected.size, actual.size, "$actual")
        expected.zip(actual).forEach { (e, a) -> near(e, a, tolerance) }
    }

    private fun SemanticsNodeInteraction.valueNow(): Float = prop(SemanticsProperties.ProgressBarRangeInfo)!!.current

    private fun ComposeUiTest.widthOf(tag: String): Float = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.width

    @Test
    fun panelsShareTheSpaceAroundTheHandle() = runComposeUiTest {
        setContent { Resizable(Modifier.size(400.dp, 100.dp).testTag("group")) { TwoPanels() } }
        waitForIdle()
        assertEquals(198f, widthOf("panel-a"))
        assertEquals(198f, widthOf("panel-b"))
        assertEquals(4f, widthOf("handle"))
        // The second panel starts after the handle.
        assertEquals(202f, onNodeWithTag("panel-b").fetchSemanticsNode().boundsInRoot.left)
        listOf("resizable", "resizable-panel", "resizable-handle").forEach { assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it) }
        assertEquals(2, onAllNodes(hasSlot("resizable-panel")).fetchSemanticsNodes().size)
        assertEquals(50f, onNodeWithTag("handle").valueNow())
        assertEquals("50%", onNodeWithTag("handle").stateText())
        assertEquals(listOf("Resize a"), onNodeWithTag("handle").prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun panelStateCarriesTheSizeAndCollapsedFlag() = runComposeUiTest {
        val seen = mutableListOf<ResizablePanelState>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp)) {
                ResizablePanel(id = "a", defaultSize = pct(30.0)) { seen += it }
                ResizableHandle(Modifier.width(4.dp))
                ResizablePanel(id = "b") { }
            }
        }
        waitForIdle()
        assertEquals(30.0, seen.last().size)
        assertFalse(seen.last().collapsed)
        assertEquals(Orientation.Horizontal, seen.last().orientation)
    }

    @Test
    fun draggingTheHandleResizesAndCommitsOnceOnRelease() = runComposeUiTest {
        val changes = mutableListOf<Pair<List<Double>, ResizableReason>>()
        val commits = mutableListOf<List<Double>>()
        setContent {
            Resizable(
                Modifier.size(400.dp, 100.dp),
                onLayoutChange = { l, d -> changes += l to d.reason },
                onLayoutCommit = { l, _ -> commits += l },
            ) { TwoPanels() }
        }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(39.6f, 0f))
            moveBy(Offset(39.6f, 0f))
            assertTrue(commits.isEmpty())
            release()
        }
        waitForIdle()
        assertTrue(changes.isNotEmpty())
        assertTrue(changes.all { it.second == ResizableReason.Drag })
        nearAll(listOf(70.0, 30.0), changes.last().first, 0.3)
        assertEquals(1, commits.size)
        assertEquals(changes.last().first, commits.single())
        near(70.0, onNodeWithTag("handle").valueNow().toDouble(), 0.3)
        assertEquals((0.7 * 396).toFloat(), widthOf("panel-a"), 1.5f)
    }

    @Test
    fun draggingBackwardsAndPastTheBoundsStops() = runComposeUiTest {
        val changes = mutableListOf<List<Double>>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { l, _ -> changes += l }) { TwoPanels(aMin = pct(20.0), aMax = pct(80.0)) }
        }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(-1000f, 0f))
            release()
        }
        waitForIdle()
        nearAll(listOf(20.0, 80.0), changes.last())
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(2000f, 0f))
            release()
        }
        waitForIdle()
        nearAll(listOf(80.0, 20.0), changes.last())
    }

    @Test
    fun escapeDuringADragRestoresTheStartLayoutWithoutCommit() = runComposeUiTest {
        val changes = mutableListOf<List<Double>>()
        val commits = mutableListOf<List<Double>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Resizable(
                    Modifier.size(400.dp, 100.dp),
                    onLayoutChange = { l, _ -> changes += l },
                    onLayoutCommit = { l, _ -> commits += l },
                ) { TwoPanels() }
            }
        }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(100f, 0f))
        }
        waitForIdle()
        nearAll(listOf(75.0, 25.0), changes.last(), 0.5)
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        nearAll(listOf(50.0, 50.0), changes.last())
        onNodeWithTag("handle").performMouseInput { release() }
        waitForIdle()
        assertTrue(commits.isEmpty())
        near(50.0, onNodeWithTag("handle").valueNow().toDouble())
    }

    @Test
    fun arrowKeysMoveByStepAndShiftByLargeStepAndCommitEachPress() = runComposeUiTest {
        val changes = mutableListOf<Pair<List<Double>, ResizableReason>>()
        val commits = mutableListOf<ResizableReason>()
        setContent {
            Resizable(
                Modifier.size(400.dp, 100.dp),
                step = 2.0,
                largeStep = 15.0,
                onLayoutChange = { l, d -> changes += l to d.reason },
                onLayoutCommit = { _, d -> commits += d.reason },
            ) { TwoPanels() }
        }
        waitForIdle()
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(52f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionLeft) }
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(48f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.DirectionRight)
            keyUp(Key.ShiftLeft)
        }
        assertEquals(63f, onNodeWithTag("handle").valueNow(), 0.01f)
        assertTrue(changes.all { it.second == ResizableReason.StepKey })
        assertEquals(List(4) { ResizableReason.StepKey }, commits)
        // Keys on the cross axis do nothing.
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionUp) }
        assertEquals(4, changes.size)
    }

    @Test
    fun homeAndEndMoveAsFarAsAllowed() = runComposeUiTest {
        setContent { Resizable(Modifier.size(400.dp, 100.dp)) { TwoPanels(aMin = pct(15.0), aMax = pct(85.0)) } }
        waitForIdle()
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals(85f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").performKeyInput { pressKey(Key.MoveHome) }
        assertEquals(15f, onNodeWithTag("handle").valueNow(), 0.01f)
    }

    @Test
    fun homeCollapsesACollapsiblePanel() = runComposeUiTest {
        val reasons = mutableListOf<ResizableReason>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { _, d -> reasons += d.reason }) { TwoPanels(aMin = pct(20.0), aCollapsible = true) }
        }
        waitForIdle()
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.MoveHome) }
        assertEquals(0f, onNodeWithTag("handle").valueNow(), 0.01f)
        assertEquals(listOf(ResizableReason.StepKey), reasons)
    }

    @Test
    fun rtlReversesTheHorizontalKeysAndTheLayout() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Resizable(Modifier.size(400.dp, 100.dp)) { TwoPanels() }
            }
        }
        waitForIdle()
        // Panel a sits on the right in RTL.
        assertTrue(onNodeWithTag("panel-a").fetchSemanticsNode().boundsInRoot.left > onNodeWithTag("panel-b").fetchSemanticsNode().boundsInRoot.left)
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(51f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(49f, onNodeWithTag("handle").valueNow(), 0.01f)
    }

    @Test
    fun rtlDragFollowsThePointer() = runComposeUiTest {
        val changes = mutableListOf<List<Double>>()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { l, _ -> changes += l }) { TwoPanels() }
            }
        }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(-39.6f, 0f))
            release()
        }
        waitForIdle()
        // Moving left in RTL grows the first panel (it is on the right).
        nearAll(listOf(60.0, 40.0), changes.last(), 0.3)
    }

    @Test
    fun enterCollapsesAndRestoresTheCollapsiblePanel() = runComposeUiTest {
        val reasons = mutableListOf<Pair<List<Double>, ResizableReason>>()
        var states = emptyList<ResizablePanelState>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), defaultLayout = listOf(35.0, 65.0), onLayoutChange = { l, d -> reasons += l to d.reason }) {
                ResizablePanel(id = "a", minSize = pct(20.0), collapsible = true, modifier = Modifier.testTag("panel-a")) { states = states + it }
                ResizableHandle(Modifier.width(4.dp).testTag("handle"), label = "Resize")
                ResizablePanel(id = "b") { }
            }
        }
        waitForIdle()
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        nearAll(listOf(0.0, 100.0), reasons.last().first)
        assertEquals(ResizableReason.Collapse, reasons.last().second)
        assertTrue(states.last().collapsed)
        // A panel collapsed to zero leaves the accessibility tree.
        assertTrue(onNodeWithTag("panel-a").fetchSemanticsNode().config.contains(SemanticsProperties.HideFromAccessibility))
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        nearAll(listOf(35.0, 65.0), reasons.last().first)
        assertFalse(states.last().collapsed)
    }

    @Test
    fun enterOnAHandleWithoutACollapsiblePanelDoesNothing() = runComposeUiTest {
        val reasons = mutableListOf<ResizableReason>()
        setContent { Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { _, d -> reasons += d.reason }) { TwoPanels() } }
        waitForIdle()
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(reasons.isEmpty())
    }

    @Test
    fun draggingPastHalfwayCollapsesAndBackReopensAtTheMinimum() = runComposeUiTest {
        val changes = mutableListOf<List<Double>>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { l, _ -> changes += l }) { TwoPanels(aMin = pct(20.0), aCollapsible = true) }
        }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            // 50 -> 20 is a 30% move, 10% more reaches half way to collapsed (0).
            moveBy(Offset(-0.35f * 396f, 0f))
        }
        waitForIdle()
        nearAll(listOf(20.0, 80.0), changes.last(), 0.5)
        onNodeWithTag("handle").performMouseInput { moveBy(Offset(-0.1f * 396f, 0f)) }
        waitForIdle()
        nearAll(listOf(0.0, 100.0), changes.last(), 0.5)
        // Back past the same point (a move of -40%) reopens at the minimum...
        onNodeWithTag("handle").performMouseInput { moveBy(Offset(0.06f * 396f, 0f)) }
        waitForIdle()
        nearAll(listOf(20.0, 80.0), changes.last(), 0.5)
        // ...and keeps following the pointer from there.
        onNodeWithTag("handle").performMouseInput { moveBy(Offset(0.14f * 396f, 0f)) }
        waitForIdle()
        nearAll(listOf(25.0, 75.0), changes.last(), 0.5)
        onNodeWithTag("handle").performMouseInput { release() }
    }

    @Test
    fun doublePressCollapsesACollapsiblePanelAndOtherwiseResetsTheHandle() = runComposeUiTest {
        val reasons = mutableListOf<ResizableReason>()
        setContent { Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { _, d -> reasons += d.reason }) { TwoPanels() } }
        waitForIdle()
        onNodeWithTag("handle").focus()
        repeat(5) { onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) } }
        assertEquals(55f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals(50f, onNodeWithTag("handle").valueNow(), 0.2f)
        assertEquals(ResizableReason.HandleReset, reasons.last())
    }

    @Test
    fun doublePressCollapsesWhenAPanelIsCollapsible() = runComposeUiTest {
        val reasons = mutableListOf<ResizableReason>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { _, d -> reasons += d.reason }) { TwoPanels(aMin = pct(20.0), aCollapsible = true) }
        }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals(0f, onNodeWithTag("handle").valueNow(), 0.2f)
        assertEquals(ResizableReason.Collapse, reasons.last())
        assertEquals(0f, widthOf("panel-a"))
    }

    @Test
    fun minAndMaxBoundTheKeys() = runComposeUiTest {
        setContent { Resizable(Modifier.size(400.dp, 100.dp), largeStep = 30.0) { TwoPanels(aMin = pct(30.0), aMax = pct(60.0)) } }
        waitForIdle()
        onNodeWithTag("handle").focus()
        repeat(3) {
            onNodeWithTag("handle").performKeyInput {
                keyDown(Key.ShiftLeft)
                pressKey(Key.DirectionRight)
                keyUp(Key.ShiftLeft)
            }
        }
        assertEquals(60f, onNodeWithTag("handle").valueNow(), 0.01f)
        assertEquals(30f..60f, onNodeWithTag("handle").prop(SemanticsProperties.ProgressBarRangeInfo)!!.range)
    }

    @Test
    fun threePanelsPassMovementToTheNextPanel() = runComposeUiTest {
        lateinit var controller: com.mikepenz.uisdk.core.change.Controller<ResizableApi>
        setContent {
            controller = rememberResizableController()
            Resizable(Modifier.size(400.dp, 100.dp), controller = controller, defaultLayout = listOf(40.0, 30.0, 30.0), largeStep = 20.0) {
                ResizablePanel(id = "a") { }
                ResizableHandle(Modifier.width(2.dp).testTag("h0"))
                ResizablePanel(id = "b", minSize = pct(25.0)) { }
                ResizableHandle(Modifier.width(2.dp).testTag("h1"))
                ResizablePanel(id = "c") { }
            }
        }
        waitForIdle()
        onNodeWithTag("h0").focus()
        onNodeWithTag("h0").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.DirectionRight)
            keyUp(Key.ShiftLeft)
        }
        // b can give 5, c gives the other 15.
        nearAll(listOf(60.0, 25.0, 15.0), layoutNow(controller), 0.01)
    }

    @Test
    fun uncontrolledCancelRefusesTheChange() = runComposeUiTest {
        setContent { Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { _, d -> d.cancel() }) { TwoPanels() } }
        waitForIdle()
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(50f, onNodeWithTag("handle").valueNow(), 0.01f)
    }

    @Test
    fun controlledLayoutFollowsTheOwnerAndARefusedChangeReverts() = runComposeUiTest {
        var layout by mutableStateOf(listOf(30.0, 70.0))
        var accept = false
        val calls = mutableListOf<List<Double>>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), layout = layout, onLayoutChange = { l, _ ->
                calls += l
                if (accept) layout = l
            }) { TwoPanels() }
        }
        waitForIdle()
        assertEquals(30f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(1, calls.size)
        assertEquals(30f, onNodeWithTag("handle").valueNow(), 0.01f)
        accept = true
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        nearAll(listOf(31.0, 69.0), layout, 0.01)
        runOnIdle { layout = listOf(80.0, 20.0) }
        waitForIdle()
        assertEquals(80f, onNodeWithTag("handle").valueNow(), 0.01f)
    }

    @Test
    fun autoSaveIdSavesOnCommitAndRestoresOnMount() = runComposeUiTest {
        val storage = InMemoryResizableStorage()
        var mounted by mutableStateOf(true)
        setContent {
            if (mounted) Resizable(Modifier.size(400.dp, 100.dp), autoSaveId = "main", storage = storage) { TwoPanels() }
        }
        waitForIdle()
        assertNull(storage.getItem(resizableStorageKey("main")))
        onNodeWithTag("handle").focus()
        repeat(3) { onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) } }
        assertEquals("[53,47]", storage.getItem(resizableStorageKey("main")))
        runOnIdle { mounted = false }
        waitForIdle()
        runOnIdle { mounted = true }
        waitForIdle()
        assertEquals(53f, onNodeWithTag("handle").valueNow(), 0.01f)
    }

    @Test
    fun aSavedLayoutWithTheWrongPanelCountIsIgnored() = runComposeUiTest {
        val storage = InMemoryResizableStorage().also { it.setItem(resizableStorageKey("x"), "[10,20,70]") }
        setContent { Resizable(Modifier.size(400.dp, 100.dp), autoSaveId = "x", storage = storage) { TwoPanels() } }
        waitForIdle()
        assertEquals(50f, onNodeWithTag("handle").valueNow(), 0.01f)
    }

    @Test
    fun savedLayoutBeatsDefaultLayout() = runComposeUiTest {
        val storage = InMemoryResizableStorage().also { it.setItem(resizableStorageKey("y"), "[25,75]") }
        setContent { Resizable(Modifier.size(400.dp, 100.dp), autoSaveId = "y", storage = storage, defaultLayout = listOf(60.0, 40.0)) { TwoPanels() } }
        waitForIdle()
        assertEquals(25f, onNodeWithTag("handle").valueNow(), 0.01f)
    }

    @Test
    fun controllerCollapsesExpandsResizesAndSetsTheLayoutWithImperativeReason() = runComposeUiTest {
        val reasons = mutableListOf<Pair<List<Double>, ResizableReason>>()
        lateinit var controller: com.mikepenz.uisdk.core.change.Controller<ResizableApi>
        setContent {
            controller = rememberResizableController()
            Resizable(Modifier.size(400.dp, 100.dp), controller = controller, onLayoutChange = { l, d -> reasons += l to d.reason }) {
                TwoPanels(aMin = pct(20.0), aCollapsible = true)
            }
        }
        waitForIdle()
        runOnIdle {
            val api = controller.target!!
            assertFalse(api.isCollapsed("a"))
            assertTrue(api.collapse("a"))
            assertTrue(api.isCollapsed("a"))
            assertTrue(api.isCollapsed(0))
            assertFalse(api.collapse("a"))
            assertTrue(api.expand("a"))
            assertEquals(50.0, api.layout[0], 0.01)
            assertTrue(api.resize("a", UiSize.Fraction(0.65)))
            assertEquals(65.0, api.layout[0], 0.01)
            assertTrue(api.resize("b", UiSize.Fraction(0.6)))
            assertEquals(40.0, api.layout[0], 0.01)
            assertTrue(api.setLayout(listOf(10.0, 90.0)))
            // Fitted to the bounds: a cannot be below its minimum unless collapsed; 10 is under half way, it collapses.
            assertEquals(0.0, api.layout[0], 0.01)
            assertFalse(api.setLayout(listOf(1.0)))
        }
        assertTrue(reasons.all { it.second == ResizableReason.Imperative })
        assertTrue(reasons.isNotEmpty())
    }

    @Test
    fun pixelBoundsHoldAsTheGroupResizesAndReportResize() = runComposeUiTest {
        var width by mutableStateOf(1000)
        val reasons = mutableListOf<Pair<List<Double>, ResizableReason>>()
        setContent {
            Resizable(Modifier.size(width.dp, 100.dp), onLayoutChange = { l, d -> reasons += l to d.reason }) {
                ResizablePanel(id = "a", defaultSize = pct(20.0), minSize = UiSize.Dp(150.dp), modifier = Modifier.testTag("panel-a")) { }
                ResizableHandle(Modifier.width(4.dp).testTag("handle"))
                ResizablePanel(id = "b") { }
            }
        }
        waitForIdle()
        // 20% of 996 is 199 px, above the 150 px minimum.
        assertEquals(199f, widthOf("panel-a"), 1f)
        assertTrue(reasons.isEmpty())
        runOnIdle { width = 400 }
        waitForIdle()
        // 20% of 396 would be 79 px: the pixel minimum holds.
        assertEquals(150f, widthOf("panel-a"), 1.5f)
        assertEquals(listOf(ResizableReason.Resize), reasons.map { it.second })
        assertEquals(2, reasons.single().first.size)
        assertEquals(37.9, reasons.single().first[0], 0.1)
    }

    @Test
    fun verticalGroupsUseUpDownKeysAndDragAlongY() = runComposeUiTest {
        val changes = mutableListOf<List<Double>>()
        setContent {
            Resizable(Modifier.size(100.dp, 400.dp), orientation = Orientation.Vertical, onLayoutChange = { l, _ -> changes += l }) {
                TwoPanels(horizontal = false)
            }
        }
        waitForIdle()
        assertEquals(198f, onNodeWithTag("panel-a").fetchSemanticsNode().boundsInRoot.height)
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionDown) }
        assertEquals(51f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(51f, onNodeWithTag("handle").valueNow(), 0.01f)
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 39.6f))
            release()
        }
        waitForIdle()
        nearAll(listOf(61.0, 39.0), changes.last(), 0.3)
    }

    @Test
    fun disabledHandlesAndGroupsIgnoreInput() = runComposeUiTest {
        val changes = mutableListOf<List<Double>>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { l, _ -> changes += l }) { TwoPanels(handleDisabled = true) }
        }
        waitForIdle()
        assertTrue(onNodeWithTag("handle").prop(SemanticsProperties.Disabled) != null)
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(50f, 0f))
            release()
        }
        waitForIdle()
        assertTrue(changes.isEmpty())
        assertFalse(onNodeWithTag("handle").hasFocus())
    }

    @Test
    fun disabledGroupDisablesEveryHandle() = runComposeUiTest {
        setContent { Resizable(Modifier.size(400.dp, 100.dp), disabled = true) { TwoPanels() } }
        waitForIdle()
        assertTrue(onNodeWithTag("handle").prop(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun accessibilitySetProgressMovesTheHandle() = runComposeUiTest {
        val sources = mutableListOf<ChangeSource>()
        setContent { Resizable(Modifier.size(400.dp, 100.dp), onLayoutChange = { _, d -> sources += d.source }) { TwoPanels() } }
        waitForIdle()
        onNodeWithTag("handle").performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(65f)) }
        waitForIdle()
        assertEquals(65f, onNodeWithTag("handle").valueNow(), 0.01f)
        assertEquals(listOf(ChangeSource.Virtual), sources)
    }

    @Test
    fun handleStateReportsDraggingAndHovering() = runComposeUiTest {
        val states = mutableListOf<ResizableHandleState>()
        val groups = mutableListOf<ResizableGroupState>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp)) { group ->
                groups += group
                ResizablePanel(id = "a") { }
                ResizableHandle(Modifier.width(8.dp).testTag("handle")) { states += it }
                ResizablePanel(id = "b") { }
            }
        }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(states.last().hovering)
        onNodeWithTag("handle").performMouseInput {
            press()
            moveBy(Offset(10f, 0f))
        }
        waitForIdle()
        assertTrue(states.last().dragging)
        assertTrue(groups.last().dragging)
        onNodeWithTag("handle").performMouseInput { release() }
        waitForIdle()
        assertFalse(states.last().dragging)
        assertFalse(groups.last().dragging)
    }

    @Test
    fun aDisabledHandleStopsACascadingMove() = runComposeUiTest {
        val api = com.mikepenz.uisdk.core.change.Controller<ResizableApi>()
        setContent {
            Resizable(Modifier.size(400.dp, 100.dp), controller = api) {
                ResizablePanel(id = "a", defaultSize = pct(30.0)) { Box(Modifier.fillMaxSize()) }
                ResizableHandle(Modifier.width(4.dp).testTag("first"), label = "a")
                ResizablePanel(id = "b", defaultSize = pct(30.0), minSize = pct(20.0)) { Box(Modifier.fillMaxSize()) }
                ResizableHandle(Modifier.width(4.dp), disabled = true, label = "b")
                ResizablePanel(id = "c") { Box(Modifier.fillMaxSize()) }
            }
        }
        onNodeWithTag("first").requestFocus()
        onNodeWithTag("first").performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        nearAll(listOf(40.0, 20.0, 40.0), layoutNow(api))
    }

    @Test
    fun aSavedLayoutBelongsToItsSetOfPanels() = runComposeUiTest {
        val storage = InMemoryResizableStorage()
        var third by androidx.compose.runtime.mutableStateOf(false)
        var mounted by androidx.compose.runtime.mutableStateOf(true)
        val api = com.mikepenz.uisdk.core.change.Controller<ResizableApi>()
        setContent {
            if (mounted) {
                Resizable(Modifier.size(400.dp, 100.dp), autoSaveId = "set", storage = storage, controller = api) {
                    ResizablePanel(id = "a") { Box(Modifier.fillMaxSize()) }
                    ResizableHandle(Modifier.width(4.dp).testTag("first"), label = "a")
                    ResizablePanel(id = if (third) "other" else "b") { Box(Modifier.fillMaxSize()) }
                }
            }
        }
        onNodeWithTag("first").requestFocus()
        onNodeWithTag("first").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        val saved = layoutNow(api)
        mounted = false
        waitForIdle()
        third = true
        mounted = true
        waitForIdle()
        nearAll(listOf(50.0, 50.0), layoutNow(api))
        mounted = false
        waitForIdle()
        third = false
        mounted = true
        waitForIdle()
        nearAll(saved, layoutNow(api))
    }
}
