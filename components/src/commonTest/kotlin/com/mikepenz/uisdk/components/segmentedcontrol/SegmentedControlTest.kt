package com.mikepenz.uisdk.components.segmentedcontrol

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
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
import com.mikepenz.uisdk.components.roving.ActivationDirection
import com.mikepenz.uisdk.components.roving.assertNotFocused
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SegmentedControlTest {
    private var indicator: SegmentedControlIndicatorState? = null

    @Composable
    private fun Control(
        value: String? = null,
        defaultValue: String? = null,
        onChange: ((String?, ChangeDetails<SegmentedControlReason>) -> Unit)? = null,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        loop: Boolean = true,
        followHover: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<SegmentedControlApi<String>>? = null,
    ) {
        SegmentedControl(
            value = value?.let { Controlled(it) },
            defaultValue = defaultValue,
            onValueChange = onChange,
            disabled = disabled,
            readOnly = readOnly,
            loop = loop,
            controller = controller,
        ) {
            Row {
                listOf("day", "week", "month", "year").forEach { v ->
                    SegmentedControlItem(v, Modifier.testTag(v).size(50.dp, 20.dp), disabled = v == "week") {}
                }
            }
            SegmentedControlIndicator(Modifier.testTag("indicator"), followHover = followHover) { indicator = it }
        }
    }

    @Test
    fun arrowsOnBothAxesMoveAndCheckSkippingDisabledAndWrap() = runComposeUiTest {
        val log = mutableListOf<Triple<String?, SegmentedControlReason, ChangeSource>>()
        setContent { Control(defaultValue = "day", onChange = { v, d -> log += Triple(v, d.reason, d.source) }) }
        onNodeWithTag("day").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("month").assertIsFocused().assertIsSelected()
        press(Key.DirectionDown)
        onNodeWithTag("year").assertIsFocused().assertIsSelected()
        press(Key.DirectionRight) // wraps
        onNodeWithTag("day").assertIsFocused().assertIsSelected()
        press(Key.DirectionUp)
        onNodeWithTag("year").assertIsFocused().assertIsSelected()
        press(Key.DirectionLeft)
        onNodeWithTag("month").assertIsFocused().assertIsSelected()
        assertEquals(listOf("month", "year", "day", "year", "month"), log.map { it.first })
        assertTrue(log.all { it.second == SegmentedControlReason.ListNavigation && it.third == ChangeSource.Keyboard })
    }

    @Test
    fun loopFalseStopsAtTheEnds() = runComposeUiTest {
        setContent { Control(defaultValue = "year", loop = false) }
        onNodeWithTag("year").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("year").assertIsFocused().assertIsSelected()
    }

    @Test
    fun tabEntersOnTheCheckedItemAndGroupIsOneTabStop() = runComposeUiTest {
        setContent {
            Column {
                Control(defaultValue = "month")
                androidx.compose.foundation.layout.Box(Modifier.testTag("after").size(10.dp).focusable())
            }
        }
        press(Key.Tab)
        onNodeWithTag("month").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun spaceChecksEnterDoesNot() = runComposeUiTest {
        setContent { Control() }
        onNodeWithTag("day").requestFocus()
        press(Key.Enter)
        onNodeWithTag("day").assertIsNotSelected()
        press(Key.Spacebar)
        onNodeWithTag("day").assertIsSelected()
    }

    @Test
    fun readOnlyMovesFocusWithoutChecking() = runComposeUiTest {
        setContent { Control(defaultValue = "day", readOnly = true) }
        onNodeWithTag("day").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("month").assertIsFocused().assertIsNotSelected()
        onNodeWithTag("day").assertIsSelected()
    }

    @Test
    fun disabledControlHasNoFocusableItems() = runComposeUiTest {
        setContent { Control(defaultValue = "day", disabled = true) }
        press(Key.Tab)
        listOf("day", "week", "month", "year").forEach { onNodeWithTag(it).assertNotFocused() }
        onNodeWithTag("month").performMouseInput { click() }
        onNodeWithTag("day").assertIsSelected()
    }

    @Test
    fun clickChecksAndReportsMouseSource() = runComposeUiTest {
        var details: ChangeDetails<SegmentedControlReason>? = null
        setContent { Control(onChange = { _, d -> details = d }) }
        onNodeWithTag("year").performMouseInput { click() }
        onNodeWithTag("year").assertIsSelected().assertIsFocused()
        assertEquals(SegmentedControlReason.ItemPress, details?.reason)
        assertEquals(ChangeSource.Mouse, details?.source)
    }

    @Test
    fun rtlSwapsHorizontalArrows() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Control(defaultValue = "day") } }
        onNodeWithTag("day").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("month").assertIsFocused().assertIsSelected()
    }

    @Test
    fun controlledValueFollowsTheCaller() = runComposeUiTest {
        var value by mutableStateOf<String?>("day")
        val requested = mutableListOf<String?>()
        setContent { Control(value = value, onChange = { v, _ -> requested += v }) }
        onNodeWithTag("day").requestFocus()
        press(Key.DirectionRight)
        assertEquals(listOf<String?>("month"), requested)
        onNodeWithTag("day").assertIsSelected()
        value = "month"
        waitForIdle()
        onNodeWithTag("month").assertIsSelected()
    }

    @Test
    fun cancelKeepsTheValue() = runComposeUiTest {
        setContent { Control(defaultValue = "day", onChange = { _, d -> d.cancel() }) }
        onNodeWithTag("year").performMouseInput { click() }
        onNodeWithTag("day").assertIsSelected()
    }

    @Test
    fun indicatorFollowsTheCheckedItemAndReportsDirection() = runComposeUiTest {
        setContent { Control() }
        assertNull(indicator?.bounds)
        assertEquals(false, indicator?.visible)
        onNodeWithTag("day").performMouseInput { click() }
        waitForIdle()
        var b = assertNotNull(indicator?.bounds)
        assertEquals(0, b.left)
        assertEquals(50, b.width)
        assertEquals(20, b.height)
        assertEquals(ActivationDirection.None, indicator?.direction)
        onNodeWithTag("year").performMouseInput { click() }
        waitForIdle()
        b = assertNotNull(indicator?.bounds)
        assertEquals(150, b.left) // week is laid out too: year is the 4th slot
        assertEquals(0, b.right)
        assertEquals(ActivationDirection.Right, indicator?.direction)
        onNodeWithTag("month").performMouseInput { click() }
        waitForIdle()
        assertEquals(ActivationDirection.Left, indicator?.direction)
        onNode(hasSlot("segmented-control-indicator")).assertExists()
    }

    @Test
    fun indicatorFollowsHoverWhenAsked() = runComposeUiTest {
        setContent { Control(defaultValue = "day", followHover = true) }
        waitForIdle()
        assertEquals(0, indicator?.bounds?.left)
        onNodeWithTag("month").performMouseInput { moveTo(center) }
        waitForIdle()
        assertEquals(100, indicator?.bounds?.left)
        onNodeWithTag("week").performMouseInput { moveTo(center) } // disabled: ignored
        waitForIdle()
        assertEquals(0, indicator?.bounds?.left)
        onNodeWithTag("month").performMouseInput { moveTo(center); moveTo(androidx.compose.ui.geometry.Offset(-500f, -500f)) }
        waitForIdle()
        assertEquals(0, indicator?.bounds?.left)
    }

    @Test
    fun controllerSetsAndFocuses() = runComposeUiTest {
        lateinit var api: SegmentedControlApi<String>
        setContent {
            val controller = rememberSegmentedControlController<String>()
            Control(controller = controller)
            androidx.compose.runtime.SideEffect { controller.target?.let { api = it } }
        }
        waitForIdle()
        assertTrue(api.setValue("year"))
        waitForIdle()
        assertEquals("year", api.value)
        assertTrue(!api.setValue("week"))
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("year").assertIsFocused()
    }
}
