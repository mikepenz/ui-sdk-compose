package com.mikepenz.uisdk.components.passwordinput

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.listpopup.ownElement
import com.mikepenz.uisdk.components.listpopup.ownField
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.numberinput.NumberInputScrubArea
import com.mikepenz.uisdk.components.numberinput.rememberNumberInputController
import kotlin.test.Test
import kotlin.test.assertEquals
import com.mikepenz.uisdk.core.number.NumberInputReason as Reason

@OptIn(ExperimentalTestApi::class)
class OwnPasswordPartsTest {
    @Test
    fun ownPartsOfAPasswordInputTypeAndReveal() = runComposeUiTest {
        val visibility = mutableListOf<Pair<Boolean, PasswordInputVisibleReason>>()
        var value = ""
        setContent {
            PasswordInput(
                onValueChange = { v, _ -> value = v },
                onVisibleChange = { v, d -> visibility += v to d.reason },
                render = { wiring, _, content -> Column(wiring) { content() } },
            ) {
                PasswordInputControl(Modifier.size(100.dp, 24.dp), render = ownField("password"))
                PasswordInputToggle(render = ownElement("toggle")) { BasicText(if (it.visible) "Hide ${api.value}" else "Show") }
            }
        }
        onNodeWithTag("password").performMouseInput { click() }
        onNodeWithTag("password").performTextInput("abc")
        assertEquals("abc", value)
        assertEquals("\u2022\u2022\u2022", onNodeWithTag("password").editableText())
        assertEquals("password-input-control", onNodeWithTag("password").prop(UiSlotKey))
        onNodeWithTag("toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(true to PasswordInputVisibleReason.TogglePress), visibility)
        assertEquals("abc", onNodeWithTag("password").editableText())
    }

    @Test
    fun ownPartsOfANumberInputStepTypeAndScrub() = runComposeUiTest {
        val values = mutableListOf<Pair<Double?, Reason>>()
        setContent {
            val controller = rememberNumberInputController()
            Column {
                NumberInput(
                    defaultValue = 3.0,
                    controller = controller,
                    onValueChange = { v, d -> values += v to d.reason },
                    render = { wiring, _, content -> Column(wiring) { content() } },
                ) {
                    NumberInputGroup(render = ownElement("group")) {
                        Column {
                            NumberInputDecrement(render = ownElement("minus")) { BasicText("-") }
                            NumberInputControl(Modifier.size(80.dp, 24.dp), render = ownField("number"))
                            NumberInputIncrement(render = ownElement("plus")) { BasicText("+ ${api.value}") }
                            NumberInputScrubArea(render = ownElement("scrub")) { BasicText("drag me") }
                        }
                    }
                }
                NumberInputScrubArea(controller, render = ownElement("outside")) { BasicText("drag too") }
            }
        }
        onNodeWithTag("plus").performMouseInput { click() }
        waitForIdle()
        assertEquals(4.0 to Reason.IncrementPress, values.last())
        onNodeWithTag("minus").performMouseInput { click() }
        onNodeWithTag("number").performMouseInput { click() }
        press(Key.DirectionUp)
        assertEquals(4.0 to Reason.StepKey, values.last())
        assertEquals("number-input-control", onNodeWithTag("number").prop(UiSlotKey))
        assertEquals("number-input-scrub-area", onNodeWithTag("scrub").prop(UiSlotKey))
        assertEquals("number-input-scrub-area", onNodeWithTag("outside").prop(UiSlotKey))
    }
}
