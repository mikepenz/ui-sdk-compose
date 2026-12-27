package com.mikepenz.uisdk.components.checkbox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.core.number.CheckedState
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CheckboxTest {
    private fun androidx.compose.ui.test.ComposeUiTest.state(tag: String): ToggleableState? =
        onNodeWithTag(tag).prop(SemanticsProperties.ToggleableState)

    @Test
    fun spaceTogglesAndExposesCheckboxRole() = runComposeUiTest {
        setContent { Checkbox(Modifier.testTag("c")) { Box(Modifier.size(10.dp)) } }
        assertEquals(Role.Checkbox, onNodeWithTag("c").prop(SemanticsProperties.Role))
        onNodeWithTag("c").focus()
        onNodeWithTag("c").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(ToggleableState.On, state("c"))
        onNodeWithTag("c").performKeyInput { pressKey(Key.Enter) }
        assertEquals(ToggleableState.On, state("c"))
    }

    @Test
    fun indeterminateBecomesCheckedOnPress() = runComposeUiTest {
        val seen = mutableListOf<CheckedState>()
        setContent {
            Checkbox(Modifier.testTag("c"), defaultChecked = CheckedState.Indeterminate, onCheckedChange = { c, _ -> seen += c }) {
                Box(Modifier.size(10.dp))
            }
        }
        assertEquals(ToggleableState.Indeterminate, state("c"))
        onNodeWithTag("c").performMouseInput { click() }
        assertEquals(ToggleableState.On, state("c"))
        assertEquals(listOf(CheckedState.Checked), seen)
    }

    @Test
    fun controlledChangeIsReportedWithPressReason() = runComposeUiTest {
        var checked by mutableStateOf(CheckedState.Unchecked)
        val reasons = mutableListOf<CheckboxReason>()
        setContent {
            Checkbox(Modifier.testTag("c"), checked = checked, onCheckedChange = { c, d ->
                reasons += d.reason
                checked = c
            }) { Box(Modifier.size(10.dp)) }
        }
        onNodeWithTag("c").performMouseInput { click() }
        assertEquals(CheckedState.Checked, checked)
        assertEquals(listOf(CheckboxReason.Press), reasons)
    }

    @Test
    fun indicatorOnlyRendersWhenCheckedUnlessKeptMounted() = runComposeUiTest {
        setContent {
            Column {
                Checkbox(Modifier.testTag("a").size(20.dp)) { CheckboxIndicator { Box(Modifier.size(5.dp).testTag("ia")) } }
                Checkbox(Modifier.testTag("b").size(20.dp)) { CheckboxIndicator(keepMounted = true) { Box(Modifier.size(5.dp).testTag("ib")) } }
            }
        }
        onNodeWithTag("ia").assertDoesNotExist()
        onNodeWithTag("ib").assertExists()
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("ia").assertExists()
    }

    @Test
    fun disabledCheckboxIgnoresInput() = runComposeUiTest {
        setContent { Checkbox(Modifier.testTag("c"), disabled = true) { Box(Modifier.size(10.dp)) } }
        onNodeWithTag("c").performMouseInput { click() }
        assertEquals(ToggleableState.Off, state("c"))
    }

    @Test
    fun groupCollectsValuesInCheckboxOrder() = runComposeUiTest {
        val changes = mutableListOf<Set<String>>()
        setContent {
            CheckboxGroup(onValueChange = { v, d ->
                changes.add(v)
                assertEquals(CheckboxGroupReason.ItemPress, d.reason)
            }) {
                Column {
                    Checkbox(Modifier.testTag("a"), value = "a") { Box(Modifier.size(10.dp)) }
                    Checkbox(Modifier.testTag("b"), value = "b") { Box(Modifier.size(10.dp)) }
                    Checkbox(Modifier.testTag("c"), value = "c") { Box(Modifier.size(10.dp)) }
                }
            }
        }
        onNodeWithTag("c").performMouseInput { click() }
        onNodeWithTag("a").performMouseInput { click() }
        assertEquals(listOf(setOf("c"), setOf("a", "c")), changes)
        onNodeWithTag("c").performMouseInput { click() }
        assertEquals(setOf("a"), changes.last())
        assertEquals(ToggleableState.Off, state("c"))
        assertEquals(ToggleableState.On, state("a"))
    }

    @Test
    fun parentCheckboxIsMixedAndSelectsEnabledChildren() = runComposeUiTest {
        val changes = mutableListOf<Set<String>>()
        setContent {
            CheckboxGroup(defaultValue = setOf("a"), onValueChange = { v, _ -> changes += v }) {
                Column {
                    Checkbox(Modifier.testTag("all"), parent = true) { Box(Modifier.size(10.dp)) }
                    Checkbox(Modifier.testTag("a"), value = "a") { Box(Modifier.size(10.dp)) }
                    Checkbox(Modifier.testTag("b"), value = "b") { Box(Modifier.size(10.dp)) }
                    Checkbox(Modifier.testTag("c"), value = "c", disabled = true) { Box(Modifier.size(10.dp)) }
                }
            }
        }
        assertEquals(ToggleableState.Indeterminate, state("all"))
        onNodeWithTag("b").performMouseInput { click() }
        assertEquals(ToggleableState.On, state("all"))
        onNodeWithTag("all").performMouseInput { click() }
        assertEquals(ToggleableState.Off, state("all"))
        assertEquals(emptySet(), changes.last())
        onNodeWithTag("all").performMouseInput { click() }
        assertEquals(setOf("a", "b"), changes.last())
    }

    @Test
    fun parentIsIndeterminateWhenSomeAreSelectedAndUsesAllValues() = runComposeUiTest {
        setContent {
            CheckboxGroup(defaultValue = setOf("a"), allValues = setOf("a", "b", "c")) {
                Column { Checkbox(Modifier.testTag("all"), parent = true) { Box(Modifier.size(10.dp)) } }
            }
        }
        assertEquals(ToggleableState.Indeterminate, state("all"))
        onNodeWithTag("all").performMouseInput { click() }
        assertEquals(ToggleableState.On, state("all"))
    }

    @Test
    fun groupDisabledAndReadOnlyBlockChildren() = runComposeUiTest {
        setContent {
            CheckboxGroup<String>(readOnly = true) { Checkbox(Modifier.testTag("a"), value = "a") { Box(Modifier.size(10.dp)) } }
        }
        onNodeWithTag("a").performMouseInput { click() }
        assertEquals(ToggleableState.Off, state("a"))
        assertEquals("checkbox", slot("checkbox").prop(com.mikepenz.uisdk.components.common.UiSlotKey))
    }
}
