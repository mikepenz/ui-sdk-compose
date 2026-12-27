package com.mikepenz.uisdk.components.tabs

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithArrowFocusTraversal
import com.mikepenz.uisdk.components.roving.ActivationDirection
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TabsTest {
    private var indicator: TabsIndicatorState? = null
    private val extra = mutableStateOf(true)

    @Composable
    private fun Demo(
        value: String? = null,
        defaultValue: String? = null,
        onChange: ((String?, ChangeDetails<TabsReason>) -> Unit)? = null,
        orientation: Orientation = Orientation.Horizontal,
        activation: TabsActivation = TabsActivation.Automatic,
        loop: Boolean = true,
        keepMounted: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<TabsApi<String>>? = null,
        dynamic: Boolean = false,
        followHover: Boolean = false,
    ) {
        Column {
            Tabs(
                value = value?.let { Controlled(it) },
                defaultValue = defaultValue,
                onValueChange = onChange,
                orientation = orientation,
                activation = activation,
                loop = loop,
                controller = controller,
            ) {
                TabsList {
                    if (orientation == Orientation.Horizontal) {
                        Row {
                            TabsTab("one", Modifier.testTag("t-one").size(50.dp, 20.dp)) {}
                            TabsTab("two", Modifier.testTag("t-two").size(50.dp, 20.dp), disabled = true) {}
                            TabsTab("three", Modifier.testTag("t-three").size(50.dp, 20.dp)) {}
                            if (!dynamic || extra.value) TabsTab("four", Modifier.testTag("t-four").size(50.dp, 20.dp)) {}
                        }
                    } else {
                        Column {
                            TabsTab("one", Modifier.testTag("t-one").size(50.dp, 20.dp)) {}
                            TabsTab("two", Modifier.testTag("t-two").size(50.dp, 20.dp), disabled = true) {}
                            TabsTab("three", Modifier.testTag("t-three").size(50.dp, 20.dp)) {}
                            TabsTab("four", Modifier.testTag("t-four").size(50.dp, 20.dp)) {}
                        }
                    }
                    TabsIndicator(followHover = followHover) { indicator = it }
                }
                listOf("one", "two", "three", "four").forEach { v ->
                    TabsPanel(v, Modifier.testTag("p-$v"), keepMounted = keepMounted) {
                        val text = remember { TextFieldState() }
                        Box(Modifier.testTag("pc-$v").size(10.dp).focusable())
                        androidx.compose.runtime.LaunchedEffect(text) {}
                    }
                }
            }
            Box(Modifier.testTag("after").size(10.dp).focusable())
        }
    }

    @Test
    fun firstEnabledTabIsSelectedByDefaultWithoutACallback() = runComposeUiTest {
        val log = mutableListOf<String?>()
        setContent { Demo(onChange = { v, _ -> log += v }) }
        waitForIdle()
        onNodeWithTag("t-one").assertIsSelected()
        onNodeWithTag("p-one").assertExists()
        onNodeWithTag("p-three").assertDoesNotExist()
        assertTrue(log.isEmpty())
    }

    @Test
    fun defaultValueIsHonoured() = runComposeUiTest {
        setContent { Demo(defaultValue = "three") }
        onNodeWithTag("t-three").assertIsSelected()
        onNodeWithTag("p-three").assertExists()
    }

    @Test
    fun tabEntersOnTheSelectedTabAndLeavesOnTheNextTab() = runComposeUiTest {
        setContent { Demo(defaultValue = "three") }
        press(Key.Tab)
        onNodeWithTag("t-three").assertIsFocused()
        press(Key.Tab)
        // the selected panel's focusable content comes next
        onNodeWithTag("pc-three").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun automaticArrowsSelectSkippingDisabledAndWrap() = runComposeUiTest {
        val log = mutableListOf<Triple<String?, TabsReason, ChangeSource>>()
        setContent { Demo(onChange = { v, d -> log += Triple(v, d.reason, d.source) }) }
        onNodeWithTag("t-one").requestFocus()
        press(Key.DirectionRight) // lands on the disabled tab: focus only
        onNodeWithTag("t-two").assertIsFocused().assertIsNotSelected()
        assertTrue(log.isEmpty())
        press(Key.DirectionRight)
        onNodeWithTag("t-three").assertIsFocused().assertIsSelected()
        press(Key.MoveEnd)
        onNodeWithTag("t-four").assertIsFocused().assertIsSelected()
        press(Key.DirectionRight) // wraps
        onNodeWithTag("t-one").assertIsFocused().assertIsSelected()
        assertEquals(listOf<String?>("three", "four", "one"), log.map { it.first })
        assertTrue(log.all { it.second == TabsReason.ListNavigation && it.third == ChangeSource.Keyboard })
    }

    @Test
    fun loopFalseStops() = runComposeUiTest {
        setContent { Demo(defaultValue = "four", loop = false) }
        onNodeWithTag("t-four").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("t-four").assertIsFocused().assertIsSelected()
        press(Key.MoveHome)
        onNodeWithTag("t-one").assertIsFocused().assertIsSelected()
    }

    @Test
    fun manualActivationMovesFocusOnlyAndEnterOrSpaceSelect() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, TabsReason>>()
        setContent { Demo(activation = TabsActivation.Manual, onChange = { v, d -> log += v to d.reason }) }
        onNodeWithTag("t-one").requestFocus()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithTag("t-three").assertIsFocused().assertIsNotSelected()
        onNodeWithTag("t-one").assertIsSelected()
        press(Key.Enter)
        onNodeWithTag("t-three").assertIsSelected()
        press(Key.DirectionRight)
        press(Key.Spacebar)
        onNodeWithTag("t-four").assertIsSelected()
        assertEquals(listOf<Pair<String?, TabsReason>>("three" to TabsReason.ItemPress, "four" to TabsReason.ItemPress), log)
    }

    @Test
    fun manualTabLeavesFromTheFocusedTabNotTheSelectedOne() = runComposeUiTest {
        setContent { Demo(activation = TabsActivation.Manual) }
        onNodeWithTag("t-one").requestFocus()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithTag("t-three").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("pc-one").assertIsFocused() // next focusable after the list, not another tab
    }

    @Test
    fun enterOnADisabledTabDoesNothing() = runComposeUiTest {
        val log = mutableListOf<String?>()
        setContent { Demo(activation = TabsActivation.Manual, onChange = { v, _ -> log += v }) }
        onNodeWithTag("t-one").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("t-two").assertIsFocused()
        press(Key.Enter)
        onNodeWithTag("t-two").performMouseInput { click() }
        assertTrue(log.isEmpty())
        onNodeWithTag("t-one").assertIsSelected()
    }

    @Test
    fun verticalOrientationUsesUpAndDown() = runComposeUiTest {
        setContent { Demo(orientation = Orientation.Vertical) }
        onNodeWithTag("t-one").requestFocus()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        onNodeWithTag("t-three").assertIsFocused().assertIsSelected()
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        onNodeWithTag("t-one").assertIsFocused().assertIsSelected()
    }

    @Test
    @IgnoreWithArrowFocusTraversal
    fun theCrossAxisArrowsAreLeftAlone() = runComposeUiTest {
        setContent { Demo(orientation = Orientation.Vertical) }
        onNodeWithTag("t-one").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("t-one").assertIsFocused()
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Demo(defaultValue = "three") } }
        onNodeWithTag("t-three").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("t-four").assertIsFocused().assertIsSelected()
        press(Key.DirectionRight)
        onNodeWithTag("t-three").assertIsFocused().assertIsSelected()
    }

    @Test
    fun clickSelectsWithItemPressAndMouse() = runComposeUiTest {
        var details: ChangeDetails<TabsReason>? = null
        setContent { Demo(onChange = { _, d -> details = d }) }
        onNodeWithTag("t-four").performMouseInput { click() }
        onNodeWithTag("t-four").assertIsSelected().assertIsFocused()
        assertEquals(TabsReason.ItemPress, details?.reason)
        assertEquals(ChangeSource.Mouse, details?.source)
        onNodeWithTag("p-four").assertExists()
        onNodeWithTag("p-one").assertDoesNotExist()
    }

    @Test
    fun keepMountedPanelsStayComposedButHidden() = runComposeUiTest {
        setContent { Demo(keepMounted = true) }
        onNodeWithTag("p-one").assertExists()
        // kept-mounted panels take no space and are hidden from accessibility
        onNodeWithTag("p-three").assertExists().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
        assertEquals(androidx.compose.ui.unit.IntSize.Zero, onNodeWithTag("p-three").fetchSemanticsNode().size)
        onNodeWithTag("t-three").performMouseInput { click() }
        assertTrue(onNodeWithTag("p-three").fetchSemanticsNode().size != androidx.compose.ui.unit.IntSize.Zero)
        onNodeWithTag("p-one").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun controlledValueFollowsTheCaller() = runComposeUiTest {
        var value by mutableStateOf<String?>("one")
        val requested = mutableListOf<String?>()
        setContent { Demo(value = value, onChange = { v, _ -> requested += v }) }
        onNodeWithTag("t-three").performMouseInput { click() }
        assertEquals(listOf<String?>("three"), requested)
        onNodeWithTag("t-one").assertIsSelected()
        value = "three"
        waitForIdle()
        onNodeWithTag("t-three").assertIsSelected()
    }

    @Test
    fun cancelKeepsTheSelection() = runComposeUiTest {
        setContent { Demo(onChange = { _, d -> d.cancel() }) }
        onNodeWithTag("t-three").performMouseInput { click() }
        onNodeWithTag("t-one").assertIsSelected()
    }

    @Test
    fun removedSelectedTabSelectsAnotherWithItemRemoved() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, TabsReason>>()
        setContent { Demo(defaultValue = "four", dynamic = true, onChange = { v, d -> log += v to d.reason }) }
        waitForIdle()
        onNodeWithTag("t-four").assertIsSelected()
        extra.value = false
        waitForIdle()
        onNodeWithTag("t-three").assertIsSelected()
        assertEquals(listOf<Pair<String?, TabsReason>>("three" to TabsReason.ItemRemoved), log)
    }

    @Test
    fun indicatorTracksTheSelectedTabWithDirection() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        var b = assertNotNull(indicator?.bounds)
        assertEquals(0, b.left)
        assertEquals(50, b.width)
        assertEquals(ActivationDirection.None, indicator?.direction)
        onNodeWithTag("t-four").performMouseInput { click() }
        waitForIdle()
        b = assertNotNull(indicator?.bounds)
        assertEquals(150, b.left)
        assertEquals(ActivationDirection.Right, indicator?.direction)
        onNodeWithTag("t-one").performMouseInput { click() }
        waitForIdle()
        assertEquals(ActivationDirection.Left, indicator?.direction)
    }

    @Test
    fun indicatorFollowsHover() = runComposeUiTest {
        setContent { Demo(followHover = true) }
        waitForIdle()
        onNodeWithTag("t-three").performMouseInput { moveTo(center) }
        waitForIdle()
        assertEquals(100, indicator?.bounds?.left)
    }

    @Test
    fun semanticsAndSlots() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-one").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        onNodeWithTag("t-two").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
        listOf("tabs", "tabs-list", "tabs-tab", "tabs-panel", "tabs-indicator").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
    }

    @Test
    fun controllerApi() = runComposeUiTest {
        lateinit var api: TabsApi<String>
        setContent {
            val c = rememberTabsController<String>()
            Demo(controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertEquals("one", api.value)
        assertTrue(api.setValue("three"))
        waitForIdle()
        onNodeWithTag("t-three").assertIsSelected()
        assertTrue(!api.setValue("two")) // disabled never selects
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("t-three").assertIsFocused()
    }

    @Test
    fun keepMountedPanelsKeepRememberedStateAcrossSelection() = runComposeUiTest {
        var selected by mutableStateOf("one")
        val seen = mutableMapOf<String, MutableSet<Any>>()
        setContent {
            Tabs(value = Controlled(selected), onValueChange = { v, _ -> selected = v!! }) {
                listOf("one", "two").forEach { v ->
                    TabsPanel(v, keepMounted = true) {
                        val token = remember { Any() }
                        SideEffect { seen.getOrPut(v) { mutableSetOf() }.add(token) }
                        Box(Modifier.size(10.dp))
                    }
                }
            }
        }
        waitForIdle()
        listOf("two", "one", "two").forEach {
            selected = it
            waitForIdle()
        }
        assertEquals(1, seen.getValue("one").size)
        assertEquals(1, seen.getValue("two").size)
    }

    @Test
    fun aKeptMountedPanelThatWasShownTakesNoSpaceAndCannotBeFocusedOnceHidden() = runComposeUiTest {
        setContent { Demo(keepMounted = true) }
        onNodeWithTag("t-three").performMouseInput { click() }
        waitForIdle()
        for (tag in listOf("p-one", "pc-one")) {
            // What a hidden panel holds is in the unmerged tree only.
            val node = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
            assertEquals(false, node.layoutInfo.isPlaced, tag)
            assertEquals(androidx.compose.ui.unit.IntSize.Zero, node.size, tag)
        }
        onNodeWithTag("t-three").requestFocus()
        press(Key.Tab)
        onNodeWithTag("pc-three").assertIsFocused()
    }
}
