package com.mikepenz.uisdk.components.radio

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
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
import com.mikepenz.uisdk.components.roving.assertNotFocused
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RadioTest {
    @Composable
    private fun Group(
        value: String? = null,
        controlled: Boolean = value != null,
        defaultValue: String? = null,
        onChange: ((String?, ChangeDetails<RadioGroupReason>) -> Unit)? = null,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        loop: Boolean = true,
        controller: com.mikepenz.uisdk.core.change.Controller<RadioGroupApi<String>>? = null,
        keepIndicator: Boolean = false,
    ) {
        RadioGroup(
            value = if (controlled) Controlled(value) else null,
            defaultValue = defaultValue,
            onValueChange = onChange,
            disabled = disabled,
            readOnly = readOnly,
            loop = loop,
            controller = controller,
        ) {
            Column {
                listOf("a", "b", "c", "d").forEach { v ->
                    Radio(v, Modifier.testTag(v).size(20.dp), disabled = v == "b") {
                        RadioIndicator(Modifier.testTag("ind-$v").size(4.dp), keepMounted = keepIndicator) {}
                    }
                }
            }
        }
    }

    @Test
    fun tabEntersOnFirstEnabledRadioWhenNothingIsChecked() = runComposeUiTest {
        setContent {
            Column {
                Group()
                androidx.compose.foundation.layout.Box(Modifier.testTag("after").size(10.dp).focusable())
            }
        }
        press(Key.Tab)
        onNodeWithTag("a").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused() // the group is exactly one tab stop
    }

    @Test
    fun tabEntersOnTheCheckedRadio() = runComposeUiTest {
        setContent { Group(defaultValue = "c") }
        press(Key.Tab)
        onNodeWithTag("c").assertIsFocused()
    }

    @Test
    fun arrowsMoveAndCheckSkippingDisabledAndWrap() = runComposeUiTest {
        val log = mutableListOf<Triple<String?, RadioGroupReason, ChangeSource>>()
        setContent { Group(defaultValue = "a", onChange = { v, d -> log += Triple(v, d.reason, d.source) }) }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused().assertIsSelected()
        onNodeWithTag("a").assertIsNotSelected()
        press(Key.DirectionRight)
        onNodeWithTag("d").assertIsFocused().assertIsSelected()
        press(Key.DirectionDown) // wraps to a
        onNodeWithTag("a").assertIsFocused().assertIsSelected()
        press(Key.DirectionUp) // wraps back to d
        onNodeWithTag("d").assertIsFocused().assertIsSelected()
        press(Key.DirectionLeft)
        onNodeWithTag("c").assertIsFocused().assertIsSelected()
        assertEquals(listOf("c", "d", "a", "d", "c"), log.map { it.first })
        assertTrue(log.all { it.second == RadioGroupReason.ListNavigation && it.third == ChangeSource.Keyboard })
    }

    @Test
    fun loopFalseStopsAtTheEnds() = runComposeUiTest {
        setContent { Group(defaultValue = "d", loop = false) }
        onNodeWithTag("d").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("d").assertIsFocused().assertIsSelected()
        press(Key.MoveHome)
        onNodeWithTag("a").assertIsFocused().assertIsSelected()
        press(Key.DirectionUp)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Group(defaultValue = "a") } }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("c").assertIsFocused().assertIsSelected()
        press(Key.DirectionRight)
        onNodeWithTag("a").assertIsFocused().assertIsSelected()
    }

    @Test
    fun spaceChecksAndEnterNeverDoes() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, RadioGroupReason>>()
        setContent { Group(onChange = { v, d -> log += v to d.reason }) }
        onNodeWithTag("a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("a").assertIsNotSelected()
        press(Key.Spacebar)
        onNodeWithTag("a").assertIsSelected()
        assertEquals(listOf<Pair<String?, RadioGroupReason>>("a" to RadioGroupReason.ItemPress), log)
    }

    @Test
    fun clickChecksWithMouseSourceAndFocusesTheRadio() = runComposeUiTest {
        var details: ChangeDetails<RadioGroupReason>? = null
        setContent { Group(onChange = { _, d -> details = d }) }
        onNodeWithTag("d").performMouseInput { click() }
        onNodeWithTag("d").assertIsSelected().assertIsFocused()
        assertEquals(RadioGroupReason.ItemPress, details?.reason)
        assertEquals(ChangeSource.Mouse, details?.source)
    }

    @Test
    fun disabledRadioCannotBeClickedOrFocused() = runComposeUiTest {
        setContent { Group(defaultValue = "a") }
        onNodeWithTag("b").performMouseInput { click() }
        onNodeWithTag("b").assertIsNotSelected().assertNotFocused()
        onNodeWithTag("a").assertIsSelected()
    }

    @Test
    fun readOnlyMovesFocusButNeverChecks() = runComposeUiTest {
        val log = mutableListOf<String?>()
        setContent { Group(defaultValue = "a", readOnly = true, onChange = { v, _ -> log += v }) }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused().assertIsNotSelected()
        press(Key.Spacebar)
        onNodeWithTag("a").assertIsSelected()
        onNodeWithTag("c").performMouseInput { click() }
        onNodeWithTag("c").assertIsNotSelected()
        assertTrue(log.isEmpty())
    }

    @Test
    fun disabledGroupIsNotFocusableNorChangeable() = runComposeUiTest {
        setContent { Group(defaultValue = "a", disabled = true) }
        press(Key.Tab)
        listOf("a", "b", "c", "d").forEach { onNodeWithTag(it).assertNotFocused() }
        onNodeWithTag("c").performMouseInput { click() }
        onNodeWithTag("c").assertIsNotSelected()
        onNodeWithTag("a").assertIsSelected()
    }

    @Test
    fun controlledValueOnlyChangesWhenTheCallerAppliesIt() = runComposeUiTest {
        var value by mutableStateOf<String?>("a")
        val requested = mutableListOf<String?>()
        setContent { Group(value = value, onChange = { v, _ -> requested += v }) }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        assertEquals(listOf<String?>("c"), requested)
        onNodeWithTag("a").assertIsSelected()
        value = "c"
        waitForIdle()
        onNodeWithTag("c").assertIsSelected()
        onNodeWithTag("a").assertIsNotSelected()
    }

    @Test
    fun controlledNullChecksNothingWithoutBecomingUncontrolled() = runComposeUiTest {
        setContent { Group(value = null, controlled = true) }
        onNodeWithTag("c").performMouseInput { click() }
        onNodeWithTag("c").assertIsNotSelected()
    }

    @Test
    fun cancelKeepsTheUncontrolledValue() = runComposeUiTest {
        setContent { Group(defaultValue = "a", onChange = { _, d -> d.cancel() }) }
        onNodeWithTag("c").performMouseInput { click() }
        onNodeWithTag("a").assertIsSelected()
        onNodeWithTag("c").assertIsNotSelected()
    }

    @Test
    fun exposesRadioSemanticsAndSlots() = runComposeUiTest {
        setContent { Group(defaultValue = "a") }
        onNodeWithTag("a").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        onNode(hasSlot("radio-group")).assertExists()
        onNode(hasSlot("radio") and androidx.compose.ui.test.hasTestTag("a")).assertExists()
        onNodeWithTag("b").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
    }

    @Test
    fun indicatorIsMountedOnlyWhileCheckedUnlessKeepMounted() = runComposeUiTest {
        var keep by mutableStateOf(false)
        setContent { Group(defaultValue = "a", keepIndicator = keep) }
        onNodeWithTag("ind-a").assertExists()
        onNodeWithTag("ind-c").assertDoesNotExist()
        onNodeWithTag("c").performMouseInput { click() }
        onNodeWithTag("ind-a").assertDoesNotExist()
        onNodeWithTag("ind-c").assertExists()
        keep = true
        waitForIdle()
        onNodeWithTag("ind-a").assertExists()
        onNode(hasSlot("radio-indicator") and androidx.compose.ui.test.hasTestTag("ind-a")).assertExists()
    }

    @Test
    fun controllerSetsValueFocusesAndRespectsDisabled() = runComposeUiTest {
        lateinit var api: RadioGroupApi<String>
        setContent {
            val controller = rememberRadioGroupController<String>()
            Group(controller = controller)
            androidx.compose.runtime.SideEffect { controller.target?.let { api = it } }
        }
        waitForIdle()
        assertNull(api.value)
        assertTrue(api.setValue("c"))
        waitForIdle()
        assertEquals("c", api.value)
        onNodeWithTag("c").assertIsSelected()
        assertFalse(api.setValue("b")) // disabled radio ignores it
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("c").assertIsFocused()
    }
}
