package com.mikepenz.uisdk.components.resizable

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** A panel that keeps its width in dp as the group resizes. A handle is 4 wide, so a 404 group shares 400. */
@OptIn(ExperimentalTestApi::class)
class ResizableWidthTest {
    private var group by mutableStateOf(404)
    private val widths = mutableListOf<Pair<Dp, ResizableReason>>()
    private val layouts = mutableListOf<Pair<List<Double>, ResizableReason>>()

    private fun ComposeUiTest.width(tag: String): Float = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.width

    private fun ComposeUiTest.resizeGroup(to: Int) {
        runOnIdle { group = to }
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key, times: Int = 1) {
        onNodeWithTag("handle").focus()
        repeat(times) { onNodeWithTag("handle").performKeyInput { pressKey(key) } }
        waitForIdle()
    }

    private fun ComposeUiTest.drag(by: Float) {
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(by, 0f))
            release()
        }
        waitForIdle()
    }

    private fun record(): (Dp, ChangeDetails<ResizableReason>) -> Unit = { w, d -> widths += w to d.reason }

    /** A sidebar that reports its width, beside the rest. */
    @Composable
    private fun Sidebar(
        size: Dp? = null,
        onSizeChange: ((Dp, ChangeDetails<ResizableReason>) -> Unit)? = record(),
        keyStep: UiSize? = null,
        collapsible: Boolean = false,
        maxSize: UiSize? = null,
        storage: ResizableStorage? = null,
        controller: Controller<ResizableApi>? = null,
    ) {
        Resizable(
            Modifier.size(group.dp, 100.dp),
            onLayoutChange = { l, d -> layouts += l to d.reason },
            keyStep = keyStep,
            autoSaveId = storage?.let { "side" },
            storage = storage,
            controller = controller,
        ) {
            ResizablePanel(
                id = "side",
                defaultSize = UiSize.Dp(100.dp),
                maxSize = maxSize,
                collapsible = collapsible,
                modifier = Modifier.testTag("side"),
                size = size,
                onSizeChange = onSizeChange,
            ) { Box(Modifier.fillMaxSize()) }
            ResizableHandle(Modifier.width(4.dp).testTag("handle"))
            ResizablePanel(id = "main", minSize = UiSize.Dp(50.dp), modifier = Modifier.testTag("main")) { Box(Modifier.fillMaxSize()) }
        }
    }

    @Test
    fun aPanelThatReportsItsWidthKeepsItWhileTheOthersTakeTheRest() = runComposeUiTest {
        setContent { Sidebar() }
        waitForIdle()
        assertEquals(100f, width("side"))
        assertEquals(300f, width("main"))
        resizeGroup(804)
        assertEquals(100f, width("side"))
        assertEquals(700f, width("main"))
        assertEquals(emptyList(), widths, "a resized group changes no width")
        assertEquals(listOf(ResizableReason.Resize), layouts.map { it.second })
        assertEquals(12.5, layouts.single().first[0], 0.001)
    }

    @Test
    fun aGroupTooSmallShowsLessAndGivesTheWidthBack() = runComposeUiTest {
        setContent { Sidebar() }
        waitForIdle()
        resizeGroup(124)
        assertEquals(70f, width("side"), "the other panel stops at its minimum")
        assertEquals(50f, width("main"))
        resizeGroup(404)
        assertEquals(100f, width("side"))
        assertEquals(emptyList(), widths)
    }

    @Test
    fun keysDragAndControllerReportTheNewWidth() = runComposeUiTest {
        lateinit var controller: Controller<ResizableApi>
        setContent {
            controller = rememberResizableController()
            Sidebar(keyStep = UiSize.Dp(16.dp), controller = controller)
        }
        waitForIdle()
        press(Key.DirectionRight)
        assertEquals(116f, width("side"))
        assertEquals(116f, widths.last().first.value, 0.01f)
        assertEquals(ResizableReason.StepKey, widths.last().second)
        drag(-30f)
        assertEquals(86f, width("side"))
        assertEquals(86f, widths.last().first.value, 0.01f)
        assertEquals(ResizableReason.Drag, widths.last().second)
        runOnIdle { assertTrue(controller.target!!.resize("side", UiSize.Dp(150.dp))) }
        waitForIdle()
        assertEquals(150f, width("side"))
        assertEquals(ResizableReason.Imperative, widths.last().second)
        resizeGroup(604)
        assertEquals(150f, width("side"), "the width the user left is the one kept")
    }

    @Test
    fun shiftArrowStillTakesTheLargeStep() = runComposeUiTest {
        setContent { Sidebar(keyStep = UiSize.Dp(16.dp)) }
        waitForIdle()
        onNodeWithTag("handle").focus()
        onNodeWithTag("handle").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.DirectionRight)
            keyUp(Key.ShiftLeft)
        }
        waitForIdle()
        assertEquals(140f, width("side"), "10% of the 400 shared")
    }

    @Test
    fun aControlledWidthFollowsTheOwner() = runComposeUiTest {
        var size by mutableStateOf(120.dp)
        setContent {
            Sidebar(size = size, keyStep = UiSize.Dp(10.dp), onSizeChange = { w, d ->
                widths += w to d.reason
                size = w
            })
        }
        waitForIdle()
        assertEquals(120f, width("side"), "the controlled width wins over defaultSize")
        press(Key.DirectionRight)
        assertEquals(130f, width("side"))
        assertEquals(130f, size.value, 0.01f)
        runOnIdle { size = 200.dp }
        waitForIdle()
        assertEquals(200f, width("side"))
        assertEquals(1, widths.size, "the owner's own change is not reported to it")
        assertEquals(listOf(ResizableReason.StepKey), layouts.map { it.second })
        resizeGroup(804)
        assertEquals(200f, width("side"))
    }

    @Test
    fun aControlledWidthTheOwnerDoesNotTakeIsPutBack() = runComposeUiTest {
        setContent { Sidebar(size = 120.dp) }
        waitForIdle()
        press(Key.DirectionRight)
        assertEquals(1, widths.size)
        assertEquals(120f, width("side"))
        drag(50f)
        assertEquals(120f, width("side"))
    }

    @Test
    fun cancelingTheWidthRefusesTheChange() = runComposeUiTest {
        setContent {
            Sidebar(onSizeChange = { w, d ->
                widths += w to d.reason
                d.cancel()
            })
        }
        waitForIdle()
        press(Key.DirectionRight)
        drag(50f)
        assertEquals(100f, width("side"))
        assertTrue(widths.isNotEmpty())
        assertEquals(emptyList(), layouts, "a refused width never reaches onLayoutChange")
    }

    @Test
    fun aCollapsedPanelStaysCollapsedAndComesBackAsWide() = runComposeUiTest {
        setContent { Sidebar(collapsible = true) }
        waitForIdle()
        press(Key.Enter)
        assertEquals(0f, width("side"))
        assertEquals(0.dp, widths.last().first)
        resizeGroup(804)
        assertEquals(0f, width("side"))
        press(Key.Enter)
        assertEquals(100f, width("side"), "as wide as before, not the same share")
        assertEquals(100f, widths.last().first.value, 0.01f)
    }

    @Test
    fun aDoublePressPutsTheStartingWidthBack() = runComposeUiTest {
        setContent { Sidebar() }
        waitForIdle()
        resizeGroup(804)
        drag(60f)
        assertEquals(160f, width("side"))
        onNodeWithTag("handle").performMouseInput { doubleClick(center) }
        waitForIdle()
        assertEquals(100f, width("side"))
        assertEquals(ResizableReason.HandleReset, widths.last().second)
    }

    @Test
    fun theSavedWidthIsRestoredIntoAGroupOfAnotherSize() = runComposeUiTest {
        val storage = InMemoryResizableStorage()
        var mounted by mutableStateOf(true)
        setContent { if (mounted) Sidebar(keyStep = UiSize.Dp(20.dp), storage = storage) }
        waitForIdle()
        press(Key.DirectionRight)
        assertEquals("[\"120px\",70]", storage.getItem(resizableStorageKey("side")))
        runOnIdle { mounted = false }
        resizeGroup(804)
        runOnIdle { mounted = true }
        waitForIdle()
        assertEquals(120f, width("side"))
    }

    @Test
    fun aMaximumBoundsAWidthSetTooLarge() = runComposeUiTest {
        setContent { Sidebar(size = 900.dp, maxSize = UiSize.Dp(150.dp)) }
        waitForIdle()
        assertEquals(150f, width("side"))
        assertEquals(emptyList(), widths)
    }

    @Test
    fun aPanelAddedBesideItDoesNotChangeTheWidth() = runComposeUiTest {
        var extra by mutableStateOf(false)
        setContent {
            Resizable(Modifier.size(group.dp, 100.dp)) {
                ResizablePanel(id = "side", defaultSize = UiSize.Fraction(0.25), modifier = Modifier.testTag("side"), onSizeChange = record()) {}
                ResizableHandle(Modifier.width(4.dp).testTag("handle"))
                ResizablePanel(id = "main", modifier = Modifier.testTag("main")) {}
                if (extra) {
                    ResizableHandle(Modifier.width(4.dp))
                    ResizablePanel(id = "extra", modifier = Modifier.testTag("extra")) {}
                }
            }
        }
        waitForIdle()
        press(Key.DirectionRight, times = 5)
        assertEquals(120f, width("side"))
        resizeGroup(408)
        runOnIdle { extra = true }
        waitForIdle()
        assertEquals(120f, width("side"))
        assertEquals(140f, width("main"))
        assertEquals(140f, width("extra"))
    }

    @Test
    fun withEveryPanelKeepingAWidthTheLastTakesTheRest() = runComposeUiTest {
        setContent {
            Resizable(Modifier.size(group.dp, 100.dp)) {
                ResizablePanel(id = "a", defaultSize = UiSize.Dp(100.dp), modifier = Modifier.testTag("side"), onSizeChange = record()) {}
                ResizableHandle(Modifier.width(4.dp))
                ResizablePanel(id = "b", defaultSize = UiSize.Dp(100.dp), modifier = Modifier.testTag("main"), onSizeChange = record()) {}
            }
        }
        waitForIdle()
        resizeGroup(804)
        assertEquals(100f, width("side"))
        assertEquals(700f, width("main"))
    }

    @Test
    fun aVerticalGroupKeepsTheHeight() = runComposeUiTest {
        setContent {
            Resizable(Modifier.size(100.dp, group.dp), orientation = Orientation.Vertical) {
                ResizablePanel(id = "a", defaultSize = UiSize.Fraction(0.25), modifier = Modifier.testTag("a"), onSizeChange = record()) {}
                ResizableHandle(Modifier.height(4.dp))
                ResizablePanel(id = "b") {}
            }
        }
        waitForIdle()
        resizeGroup(604)
        assertEquals(100f, onNodeWithTag("a").fetchSemanticsNode().boundsInRoot.height)
    }

    @Test
    fun widthsBoundsAndStepsAreDpNotPixels() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                Resizable(Modifier.requiredSize(404.dp, 100.dp), keyStep = UiSize.Dp(10.dp)) {
                    ResizablePanel(id = "a", defaultSize = UiSize.Dp(100.dp), modifier = Modifier.testTag("side"), onSizeChange = record()) {}
                    ResizableHandle(Modifier.width(4.dp).testTag("handle"))
                    ResizablePanel(id = "b", maxSize = UiSize.Dp(320.dp)) {}
                }
            }
        }
        waitForIdle()
        assertEquals(200f, width("side"), "100 dp at density 2")
        press(Key.DirectionRight)
        assertEquals(220f, width("side"))
        assertEquals(110f, widths.last().first.value, 0.01f)
        // The other panel stops at 320 dp of the 400.
        press(Key.MoveHome)
        assertEquals(80f, widths.last().first.value, 0.01f)
    }

    @Test
    fun escapeDuringADragPutsTheWidthBack() = runComposeUiTest {
        setContent { PopupHost { Sidebar() } }
        waitForIdle()
        onNodeWithTag("handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(60f, 0f))
        }
        waitForIdle()
        assertEquals(160f, width("side"))
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(100f, width("side"))
        assertEquals(100f, widths.last().first.value, 0.01f)
        onNodeWithTag("handle").performMouseInput { release() }
        resizeGroup(804)
        assertEquals(100f, width("side"))
    }

    @Test
    fun aControlledLayoutSizesThePanelsAndStillReportsTheWidth() = runComposeUiTest {
        var layout by mutableStateOf(listOf(25.0, 75.0))
        setContent {
            Resizable(Modifier.size(group.dp, 100.dp), layout = layout, onLayoutChange = { l, _ -> layout = l }) {
                ResizablePanel(id = "a", modifier = Modifier.testTag("side"), onSizeChange = record()) {}
                ResizableHandle(Modifier.width(4.dp).testTag("handle"))
                ResizablePanel(id = "b") {}
            }
        }
        waitForIdle()
        press(Key.DirectionRight)
        assertEquals(104f, widths.single().first.value, 0.01f)
        resizeGroup(804)
        assertEquals(208f, width("side"), "a share, as `layout` says")
    }

    @Test
    fun aControlledWidthInAControlledLayoutIsRefused() = runComposeUiTest {
        // Inside the test: on web it returns before its block has run.
        val failure = assertFailsWith<IllegalArgumentException> {
            setContent {
                Resizable(Modifier.size(404.dp, 100.dp), layout = listOf(50.0, 50.0)) {
                    ResizablePanel(id = "a", size = 100.dp) {}
                    ResizableHandle(Modifier.width(4.dp))
                    ResizablePanel(id = "b") {}
                }
            }
            waitForIdle()
        }
        assertTrue("`size`" in failure.message.orEmpty())
    }
}
