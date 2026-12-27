package com.mikepenz.uisdk.components.toolbar

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithoutCaretKeys
import com.mikepenz.uisdk.components.roving.assertNotFocused
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ToolbarTest {
    private val clicks = mutableListOf<String>()
    private val field = TextFieldState("hello")

    @Composable
    private fun Bar(
        orientation: Orientation = Orientation.Horizontal,
        loop: Boolean = true,
        disabled: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<ToolbarApi>? = null,
        withInput: Boolean = true,
        toggled: MutableList<Set<String>> = mutableListOf(),
        checked: MutableList<String?> = mutableListOf(),
    ) {
        Column {
            Toolbar(orientation = orientation, loop = loop, disabled = disabled, controller = controller) {
                ToolbarButton({ clicks += "b1" }, Modifier.testTag("b1").size(20.dp)) {}
                ToolbarGroup {
                    ToggleGroup<String>(onValueChange = { v, _ -> toggled += setOfNotNull(v) }) {
                        Toggle("x", Modifier.testTag("tx").size(20.dp)) {}
                        Toggle("y", Modifier.testTag("ty").size(20.dp)) {}
                    }
                }
                ToolbarSeparator(Modifier.size(2.dp))
                SegmentedControl<String>(onValueChange = { v, _ -> checked += v }) {
                    SegmentedControlItem("s1", Modifier.testTag("s1").size(20.dp)) {}
                    SegmentedControlItem("s2", Modifier.testTag("s2").size(20.dp)) {}
                }
                ToolbarButton({ clicks += "dis" }, Modifier.testTag("dis").size(20.dp), disabled = true) {}
                ToolbarButton({ clicks += "skip" }, Modifier.testTag("skip").size(20.dp), disabled = true, focusableWhenDisabled = false) {}
                if (withInput) ToolbarInput(field, Modifier.testTag("input").size(60.dp, 20.dp))
                ToolbarLink({ clicks += "link" }, Modifier.testTag("link").size(20.dp)) {}
                ToolbarItem(Modifier.size(20.dp)) { mod, _ -> Box(mod.testTag("custom").size(20.dp)) }
            }
            Box(Modifier.testTag("after").size(10.dp).focusable())
        }
    }

    @Test
    fun oneTabStopAndArrowsWalkHeterogeneousItemsInOrderWithoutPressing() = runComposeUiTest {
        val toggled = mutableListOf<Set<String>>()
        val checked = mutableListOf<String?>()
        setContent { Bar(toggled = toggled, checked = checked) }
        press(Key.Tab)
        onNodeWithTag("b1").assertIsFocused()
        listOf("tx", "ty", "s1", "s2", "dis").forEach {
            press(Key.DirectionRight)
            onNodeWithTag(it).assertIsFocused()
        }
        press(Key.DirectionRight) // "skip" is not focusable
        onNodeWithTag("input").assertIsFocused()
        assertTrue(toggled.isEmpty() && checked.isEmpty())
        onNodeWithTag("tx").assertIsOff()
        onNodeWithTag("s1").assertIsNotSelected()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun tabReentersOnTheLastFocusedItem() = runComposeUiTest {
        setContent { Bar() }
        press(Key.Tab)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithTag("ty").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("ty").assertIsFocused()
    }

    @Test
    fun loopWrapsAndLoopFalseStops() = runComposeUiTest {
        setContent { Bar(withInput = false) }
        press(Key.Tab)
        press(Key.DirectionLeft)
        onNodeWithTag("custom").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("b1").assertIsFocused()
    }

    @Test
    fun loopFalseStopsAtTheEnds() = runComposeUiTest {
        setContent { Bar(loop = false, withInput = false) }
        press(Key.Tab)
        press(Key.DirectionLeft)
        onNodeWithTag("b1").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("custom").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("custom").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("b1").assertIsFocused()
    }

    @Test
    fun verticalToolbarUsesUpAndDown() = runComposeUiTest {
        setContent { Bar(orientation = Orientation.Vertical, withInput = false) }
        press(Key.Tab)
        press(Key.DirectionRight)
        onNodeWithTag("b1").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("tx").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("b1").assertIsFocused()
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Bar(withInput = false) } }
        press(Key.Tab)
        onNodeWithTag("b1").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("tx").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("b1").assertIsFocused()
    }

    @Test
    fun enterAndSpacePressButtonsTogglesAndSegments() = runComposeUiTest {
        val toggled = mutableListOf<Set<String>>()
        val checked = mutableListOf<String?>()
        setContent { Bar(toggled = toggled, checked = checked) }
        press(Key.Tab)
        press(Key.Spacebar)
        press(Key.Enter)
        assertEquals(listOf("b1", "b1"), clicks)
        press(Key.DirectionRight)
        press(Key.Spacebar)
        onNodeWithTag("tx").assertIsOn()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.Enter)
        onNodeWithTag("s1").assertIsSelected() // Enter checks inside a toolbar
        press(Key.DirectionRight)
        press(Key.Spacebar)
        onNodeWithTag("s2").assertIsSelected()
        assertEquals(listOf(setOf("x")), toggled)
        assertEquals(listOf<String?>("s1", "s2"), checked)
    }

    @Test
    fun linkFollowsOnEnterButNotSpace() = runComposeUiTest {
        setContent { Bar(withInput = false) }
        onNodeWithTag("b1").requestFocus()
        press(Key.MoveEnd)
        press(Key.DirectionLeft)
        onNodeWithTag("link").assertIsFocused()
        press(Key.Spacebar)
        assertTrue("link" !in clicks)
        press(Key.Enter)
        assertEquals(listOf("link"), clicks)
    }

    @Test
    fun disabledItemsStayFocusableAndIgnorePresses() = runComposeUiTest {
        setContent { Bar() }
        onNodeWithTag("dis").requestFocus()
        // not the tab stop: reach it with arrows instead
        press(Key.Tab)
        listOf("tx", "ty", "s1", "s2", "dis").forEach { press(Key.DirectionRight) }
        onNodeWithTag("dis").assertIsFocused()
        press(Key.Spacebar)
        press(Key.Enter)
        onNodeWithTag("dis").performMouseInput { click() }
        assertTrue("dis" !in clicks)
    }

    @Test
    fun disabledToolbarKeepsItemsFocusableButBlocksPresses() = runComposeUiTest {
        val toggled = mutableListOf<Set<String>>()
        val checked = mutableListOf<String?>()
        setContent { Bar(disabled = true, toggled = toggled, checked = checked) }
        press(Key.Tab)
        onNodeWithTag("b1").assertIsFocused()
        press(Key.Spacebar)
        press(Key.DirectionRight)
        onNodeWithTag("tx").assertIsFocused()
        press(Key.Spacebar)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithTag("s1").assertIsFocused()
        press(Key.Spacebar)
        assertTrue(clicks.isEmpty() && toggled.isEmpty() && checked.isEmpty())
    }

    private fun androidx.compose.ui.test.ComposeUiTest.focusInputFromTheRight() {
        onNodeWithTag("b1").requestFocus()
        press(Key.MoveEnd)
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        onNodeWithTag("input").assertIsFocused()
    }

    @Test
    @IgnoreWithoutCaretKeys
    fun inputKeepsHomeEndAndArrowsUntilTheCaretReachesTheEdge() = runComposeUiTest {
        field.edit { replace(0, length, "hello"); selection = TextRange(0) }
        setContent { Bar() }
        focusInputFromTheRight()
        assertEquals(0, field.selection.start) // entered moving backward: caret at the start
        press(Key.DirectionRight) // moves the caret, focus stays
        onNodeWithTag("input").assertIsFocused()
        assertEquals(1, field.selection.start)
        press(Key.MoveEnd) // End belongs to the caret
        onNodeWithTag("input").assertIsFocused()
        assertEquals(5, field.selection.start)
        press(Key.MoveHome)
        onNodeWithTag("input").assertIsFocused()
        assertEquals(0, field.selection.start)
        press(Key.DirectionLeft) // caret at the start: leaves backward ("skip" is not focusable)
        onNodeWithTag("dis").assertIsFocused()
        press(Key.DirectionRight) // entering forward puts the caret at the end
        onNodeWithTag("input").assertIsFocused()
        assertEquals(5, field.selection.start)
        press(Key.DirectionRight)
        onNodeWithTag("link").assertIsFocused()
    }

    @Test
    @IgnoreWithoutCaretKeys
    fun inputWithASelectionKeepsTheArrow() = runComposeUiTest {
        field.edit { replace(0, length, "abc"); selection = TextRange(0) }
        setContent { Bar() }
        focusInputFromTheRight()
        field.edit { selection = TextRange(0, 3) }
        waitForIdle()
        press(Key.DirectionLeft) // selection collapses to the start, focus stays
        onNodeWithTag("input").assertIsFocused()
        assertEquals(0, field.selection.start)
        press(Key.DirectionLeft)
        onNodeWithTag("dis").assertIsFocused()
    }

    /** The toolbar's half of the caret rule, with the caret placed by the test so every platform runs it. */
    @Test
    fun arrowsLeaveTheInputOnlyFromTheMatchingEdge() = runComposeUiTest {
        setContent { Bar() }
        focusInputFromTheRight()
        fun place(range: TextRange) {
            field.edit { selection = range }
            waitForIdle()
        }
        place(TextRange(2))
        press(Key.DirectionLeft)
        onNodeWithTag("input").assertIsFocused()
        place(TextRange(2))
        press(Key.DirectionRight)
        onNodeWithTag("input").assertIsFocused()
        place(TextRange(0, 3))
        press(Key.DirectionLeft)
        onNodeWithTag("input").assertIsFocused()
        place(TextRange(0))
        press(Key.DirectionLeft)
        onNodeWithTag("dis").assertIsFocused()
        press(Key.DirectionRight) // entering forward puts the caret at the end
        onNodeWithTag("input").assertIsFocused()
        assertEquals(TextRange(5), field.selection)
        press(Key.DirectionRight)
        onNodeWithTag("link").assertIsFocused()
    }

    @Test
    fun clickingTheInputFocusesItAndMakesItTheTabStop() = runComposeUiTest {
        setContent { Bar() }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("input").assertIsFocused()
    }

    @Test
    fun noItemStandsInForAFieldThatHoldsTheTabStop() = runComposeUiTest {
        setContent {
            Column {
                Box(Modifier.testTag("before").size(10.dp).focusable())
                Bar()
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("before").requestFocus()
        press(Key.Tab)
        onNodeWithTag("input").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("input").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun controllerFocusesTheTabStop() = runComposeUiTest {
        lateinit var api: ToolbarApi
        setContent {
            val c = rememberToolbarController()
            Bar(controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("b1").assertIsFocused()
        press(Key.DirectionRight)
        press(Key.Tab, shift = true)
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("tx").assertIsFocused()
    }

    @Test
    fun exposesSlots() = runComposeUiTest {
        setContent { Bar() }
        listOf("toolbar", "toolbar-button", "toolbar-group", "toolbar-separator", "toolbar-input", "toolbar-link", "toolbar-item", "toggle-group", "segmented-control").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
        onNodeWithTag("skip").assertNotFocused()
    }
}
