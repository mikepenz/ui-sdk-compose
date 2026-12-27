package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.field.FieldLabelState
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.input.InputGroup
import com.mikepenz.uisdk.components.input.InputGroupState
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.numberinput.NumberInputState
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.otpinput.OtpInputState
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import com.mikepenz.uisdk.components.toggle.ToggleGroupState
import com.mikepenz.uisdk.components.toggle.ToggleState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** State that parts hand to their content, matching ui-sdk's data attributes. */
@OptIn(ExperimentalTestApi::class)
class PartStateTest {
    @Test
    fun fieldLabelSeesTheFieldFlags() = runComposeUiTest {
        var seen: FieldLabelState? = null
        setContent {
            Field(invalid = true) {
                FieldLabel { seen = it }
                Input(Modifier.testTag("input"), required = true)
            }
        }
        onNodeWithTag("input").performClick()
        waitForIdle()
        val state = checkNotNull(seen)
        assertTrue(state.invalid)
        assertTrue(state.required)
        assertTrue(state.focused)
    }

    @Test
    fun inputGroupSeesTheStateOfItsInput() = runComposeUiTest {
        var seen: InputGroupState? = null
        setContent {
            InputGroup {
                seen = it
                Input(defaultValue = "a", readOnly = true)
            }
        }
        waitForIdle()
        assertEquals(InputGroupState(filled = true, disabled = false, readOnly = true), seen)
    }

    @Test
    fun numberInputGroupSeesTheValue() = runComposeUiTest {
        var seen: NumberInputState? = null
        setContent { NumberInput(defaultValue = 3.0, disabled = true) { NumberInputGroup { seen = it } } }
        waitForIdle()
        assertEquals(3.0, seen?.value)
        assertEquals(true, seen?.disabled)
    }

    @Test
    fun otpSeparatorSeesDisabled() = runComposeUiTest {
        var seen: OtpInputState? = null
        setContent { OtpInput(maxLength = 4, disabled = true) { OtpInputSeparator { seen = it } } }
        waitForIdle()
        assertEquals(true, seen?.disabled)
    }

    @Test
    fun togglesReportOrientationAndIcons() = runComposeUiTest {
        var group: ToggleGroupState<String>? = null
        var iconed: ToggleState? = null
        var alone: ToggleState? = null
        setContent {
            ToggleGroup<String>(orientation = Orientation.Vertical) { state ->
                group = state
                Toggle("a") {
                    iconed = it
                    ToggleIcon(Modifier.size(4.dp)) {}
                }
            }
            Toggle {
                alone = it
                BasicText("b")
            }
        }
        waitForIdle()
        assertEquals(Orientation.Vertical, iconed?.orientation)
        assertEquals(true, iconed?.hasIcon)
        assertEquals(true, group?.hasIcons)
        assertNull(alone?.orientation)
        assertEquals(false, alone?.hasIcon)
    }
}
