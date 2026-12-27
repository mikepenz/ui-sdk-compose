package com.mikepenz.uisdk.components.switch

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SwitchTest {
    private fun androidx.compose.ui.test.ComposeUiTest.checked(): ToggleableState? =
        slot("switch").prop(SemanticsProperties.ToggleableState)

    @Test
    fun uncontrolledSpaceToggles() = runComposeUiTest {
        val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()
        setContent {
            Switch(onCheckedChange = { c, d -> calls += Triple(c, d.reason, d.source) }) { Box(Modifier.size(10.dp)) }
        }
        assertEquals(ToggleableState.Off, checked())
        slot("switch").focus()
        slot("switch").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(ToggleableState.On, checked())
        assertEquals(listOf(Triple(true, SwitchReason.Press, ChangeSource.Keyboard)), calls)
        slot("switch").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(ToggleableState.Off, checked())
    }

    @Test
    fun enterNeverToggles() = runComposeUiTest {
        var count = 0
        setContent { Switch(onCheckedChange = { _, _ -> count++ }) { Box(Modifier.size(10.dp)) } }
        slot("switch").focus()
        slot("switch").performKeyInput { pressKey(Key.Enter) }
        assertEquals(0, count)
        assertEquals(ToggleableState.Off, checked())
    }

    @Test
    fun clickToggles() = runComposeUiTest {
        val sources = mutableListOf<ChangeSource>()
        setContent { Switch(onCheckedChange = { _, d -> sources += d.source }) { Box(Modifier.size(10.dp)) } }
        slot("switch").performMouseInput { click() }
        assertEquals(ToggleableState.On, checked())
        assertEquals(listOf(ChangeSource.Mouse), sources)
    }

    @Test
    fun rolesAndSlots() = runComposeUiTest {
        setContent { Switch { Box(Modifier.size(10.dp)) } }
        assertEquals(Role.Switch, slot("switch").prop(SemanticsProperties.Role))
    }

    @Test
    fun controlledFollowsTheParentAndCanRefuse() = runComposeUiTest {
        var checked by mutableStateOf(false)
        var accept = false
        setContent {
            Switch(checked = checked, onCheckedChange = { c, _ -> if (accept) checked = c }) { Box(Modifier.size(10.dp)) }
        }
        slot("switch").performMouseInput { click() }
        assertEquals(ToggleableState.Off, checked())
        accept = true
        slot("switch").performMouseInput { click() }
        assertEquals(ToggleableState.On, checked())
        checked = false
        waitForIdle()
        assertEquals(ToggleableState.Off, checked())
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
        setContent { Switch(onCheckedChange = { _, d -> d.cancel() }) { Box(Modifier.size(10.dp)) } }
        slot("switch").performMouseInput { click() }
        assertEquals(ToggleableState.Off, checked())
    }

    @Test
    fun disabledAndReadOnlyDoNotChange() = runComposeUiTest {
        setContent {
            Switch(disabled = true) { Box(Modifier.size(10.dp)) }
        }
        slot("switch").performMouseInput { click() }
        assertEquals(ToggleableState.Off, checked())
    }

    @Test
    fun readOnlyStaysFocusableButDoesNotChange() = runComposeUiTest {
        setContent { Switch(readOnly = true) { Box(Modifier.size(10.dp)) } }
        slot("switch").focus()
        assertTrue(slot("switch").hasFocus())
        slot("switch").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(ToggleableState.Off, checked())
    }

    @Test
    fun thumbReceivesState() = runComposeUiTest {
        val seen = mutableListOf<Boolean>()
        setContent {
            Switch(Modifier.size(20.dp), defaultChecked = true) {
                SwitchThumb { seen += it.checked }
            }
        }
        assertEquals(true, seen.last())
        slot("switch").performMouseInput { click() }
        waitForIdle()
        assertEquals(false, seen.last())
    }

    @Test
    fun controllerTogglesAndReportsImperativeReason() = runComposeUiTest {
        val reasons = mutableListOf<SwitchReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<SwitchApi>>()
        setContent {
            val c = rememberSwitchController()
            apis += c
            Switch(controller = c, onCheckedChange = { _, d -> reasons += d.reason }) { Box(Modifier.size(10.dp)) }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.toggle() })
        waitForIdle()
        assertEquals(ToggleableState.On, checked())
        assertEquals(listOf(SwitchReason.Imperative), reasons)
        assertEquals(true, apis.last().call { it.checked })
    }

    @Test
    fun fieldLabelPressTogglesAndNamesTheSwitch() = runComposeUiTest {
        setContent {
            Field {
                FieldLabel(text = "Airplane mode") { Box(Modifier.size(10.dp)) }
                Switch { Box(Modifier.size(10.dp)) }
            }
        }
        assertEquals(listOf("Airplane mode"), slot("switch").prop(SemanticsProperties.ContentDescription))
        slot("field-label").performMouseInput { click() }
        assertEquals(ToggleableState.On, checked())
    }
}
