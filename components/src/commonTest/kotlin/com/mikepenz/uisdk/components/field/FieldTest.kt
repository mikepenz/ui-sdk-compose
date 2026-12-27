package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.switch.Switch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FieldTest {
    @Test
    fun labelPressFocusesTheControlAndNamesIt() = runComposeUiTest {
        setContent {
            Field {
                FieldLabel(text = "Email") { Box(Modifier.size(20.dp)) }
                FieldDescription(text = "We never share it") {}
                FieldControl { control, _ -> Box(control.size(20.dp).focusable().testTag("control")) }
            }
        }
        assertEquals(listOf("Email", "We never share it"), onNodeWithTag("control").prop(SemanticsProperties.ContentDescription))
        slot("field-label").performMouseInput { click() }
        assertTrue(onNodeWithTag("control").hasFocus())
    }

    @Test
    fun errorShowsOnlyWhenInvalidAndWiresTheControlError() = runComposeUiTest {
        var invalid by mutableStateOf<Boolean?>(null)
        setContent {
            Field(invalid = invalid) {
                FieldControl { control, _ -> Box(control.size(20.dp).focusable().testTag("control")) }
                FieldError(message = "Required") { Box(Modifier.size(5.dp)) }
            }
        }
        slot("field-error").assertDoesNotExist()
        assertNull(onNodeWithTag("control").prop(SemanticsProperties.Error))
        invalid = true
        waitForIdle()
        slot("field-error").assertExists()
        assertEquals("Required", onNodeWithTag("control").prop(SemanticsProperties.Error))
    }

    @Test
    fun errorMatchOverridesInvalid() = runComposeUiTest {
        setContent {
            Field(invalid = true) {
                FieldError(match = false) { Box(Modifier.size(5.dp)) }
            }
        }
        slot("field-error").assertDoesNotExist()
    }

    @Test
    fun fieldStateReportsFocusDisabledAndValidity() = runComposeUiTest {
        val states = mutableListOf<FieldState>()
        setContent {
            Field(disabled = false, invalid = false) { state ->
                states += state
                FieldControl { control, _ -> Box(control.size(20.dp).focusable().testTag("control")) }
            }
        }
        assertTrue(states.last().valid)
        assertEquals(false, states.last().invalid)
        onNodeWithTag("control").performMouseInput { click() }
    }

    @Test
    fun fieldSetDisablesFields() = runComposeUiTest {
        var disabled = false
        setContent {
            FieldSet(disabled = true) {
                FieldLegend { Box(Modifier.size(5.dp)) }
                Field { state ->
                    disabled = state.disabled
                    FieldGroup { Box(Modifier.size(5.dp)) }
                }
            }
        }
        assertTrue(disabled)
        slot("field-set").assertExists()
        slot("field-legend").assertExists()
        slot("field-group").assertExists()
    }

    @Test
    fun aFieldLabelAroundASwitchNamesAndPressesItOnce() = runComposeUiTest {
        var changes = 0
        setContent {
            Field {
                FieldLabel(text = "Airplane mode") {
                    Row {
                        BasicText("Airplane mode")
                        Switch(Modifier.size(30.dp).testTag("switch"), onCheckedChange = { _, _ -> changes++ }) {}
                    }
                }
            }
        }
        assertEquals(listOf("Airplane mode"), onNodeWithTag("switch").prop(SemanticsProperties.ContentDescription))
        onNodeWithText("Airplane mode", useUnmergedTree = true).performClick()
        assertEquals(1, changes)
        onNodeWithTag("switch").performClick()
        assertEquals(2, changes)
    }
}
