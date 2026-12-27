package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.numberinput.NumberInputScrubArea
import com.mikepenz.uisdk.components.numberinput.NumberInputStepState
import com.mikepenz.uisdk.components.numberinput.rememberNumberInputController
import com.mikepenz.uisdk.components.passwordinput.PasswordAutoComplete
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInputApi
import com.mikepenz.uisdk.components.passwordinput.PasswordInputVisibleReason
import com.mikepenz.uisdk.components.passwordinput.rememberPasswordInputController
import com.mikepenz.uisdk.components.slider.RangeSlider
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.SwitchApi
import com.mikepenz.uisdk.components.switch.SwitchReason
import com.mikepenz.uisdk.components.switch.rememberSwitchController
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toggle.ToggleApi
import com.mikepenz.uisdk.components.toggle.ToggleReason
import com.mikepenz.uisdk.components.toggle.rememberToggleController
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.number.NumberInputReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FormControlOptionsTest {
    private fun ComposeUiTest.type(slot: String, key: Key, char: Char, shift: Boolean = false) {
        slot(slot).performKeyPress(testKeyDown(key, codePoint = char.code, shift = shift))
        waitForIdle()
    }

    @Test
    fun capsLockFollowsTypedLettersAndClearsOnBlur() = runComposeUiTest {
        setContent {
            Column {
                PasswordInput { state ->
                    Column {
                        PasswordInputControl(Modifier.size(100.dp, 20.dp))
                        BasicText(if (state.capsLock) "caps" else "no caps")
                    }
                }
                Switch(Modifier.size(20.dp)) {}
            }
        }
        slot("password-input-control").focus()
        type("password-input-control", Key.A, 'A')
        onNodeWithText("caps").assertExists()
        type("password-input-control", Key.B, 'B', shift = true)
        onNodeWithText("no caps").assertExists()
        type("password-input-control", Key.C, 'c', shift = true)
        onNodeWithText("caps").assertExists()
        slot("switch").focus()
        waitForIdle()
        onNodeWithText("no caps").assertExists()
    }

    @Test
    fun autoCompleteAndToggleVisible() = runComposeUiTest {
        lateinit var controller: Controller<PasswordInputApi>
        val reasons = mutableListOf<Pair<Boolean, PasswordInputVisibleReason>>()
        setContent {
            val c = rememberPasswordInputController()
            controller = c
            PasswordInput(controller = c, autoComplete = PasswordAutoComplete.NewPassword, onVisibleChange = { v, d -> reasons += v to d.reason }) {
                PasswordInputControl(Modifier.size(100.dp, 20.dp))
            }
        }
        assertEquals(ContentType.NewPassword, slot("password-input-control").prop(SemanticsProperties.ContentType))
        runOnIdle { controller.call { it.toggleVisible() } }
        runOnIdle { controller.call { it.toggleVisible(PasswordInputVisibleReason.PageHide) } }
        assertEquals(listOf(true to PasswordInputVisibleReason.Imperative, false to PasswordInputVisibleReason.PageHide), reasons)
    }

    @Test
    fun controllerWritesReportTheGivenReason() = runComposeUiTest {
        lateinit var switch: Controller<SwitchApi>
        lateinit var toggle: Controller<ToggleApi>
        val switchReasons = mutableListOf<SwitchReason>()
        val toggleReasons = mutableListOf<ToggleReason>()
        setContent {
            val s = rememberSwitchController()
            val t = rememberToggleController()
            switch = s
            toggle = t
            Column {
                Switch(Modifier.size(20.dp), controller = s, onCheckedChange = { _, d -> switchReasons += d.reason }) {}
                Toggle(Modifier.size(20.dp), controller = t, onPressedChange = { _, d -> toggleReasons += d.reason }) {}
            }
        }
        runOnIdle {
            switch.call { it.toggle(SwitchReason.Restore) }
            switch.call { it.setChecked(false) }
            toggle.call { it.toggle(ToggleReason.Press) }
            toggle.call { it.setPressed(false) }
        }
        assertEquals(listOf(SwitchReason.Restore, SwitchReason.Imperative), switchReasons)
        assertEquals(listOf(ToggleReason.Press, ToggleReason.Imperative), toggleReasons)
    }

    @Test
    fun oneStepButtonCanBeTurnedOff() = runComposeUiTest {
        lateinit var up: NumberInputStepState
        lateinit var down: NumberInputStepState
        val values = mutableListOf<Double?>()
        setContent {
            NumberInput(defaultValue = 5.0, min = 0.0, onValueChange = { v, _ -> values += v }) {
                Column {
                    NumberInputIncrement(Modifier.size(20.dp), disabled = true) { up = it }
                    NumberInputDecrement(Modifier.size(20.dp)) { down = it }
                }
            }
        }
        slot("number-input-increment").performMouseInput { click() }
        slot("number-input-decrement").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<Double?>(4.0), values)
        assertTrue(up.disabled)
        assertFalse(up.canStep)
        assertTrue(down.canStep)
        assertEquals(4.0, down.value)
        assertTrue(slot("number-input-increment").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun aScrubAreaOutsideTheInputScrubsIt() = runComposeUiTest {
        val values = mutableListOf<Pair<Double?, NumberInputReason>>()
        val commits = mutableListOf<Double?>()
        setContent {
            val controller = rememberNumberInputController()
            Column {
                NumberInputScrubArea(controller, pixelsPerStep = 10.0) { Box(Modifier.size(200.dp, 20.dp)) }
                NumberInput(
                    defaultValue = 1.0,
                    controller = controller,
                    onValueChange = { v, d -> values += v to d.reason },
                    onValueCommit = { v, _ -> commits += v },
                ) {}
            }
        }
        slot("number-input-scrub-area").performMouseInput {
            moveTo(Offset(10f, 10f))
            press()
            moveBy(Offset(30f, 0f))
            release()
        }
        waitForIdle()
        assertEquals(listOf<Pair<Double?, NumberInputReason>>(4.0 to NumberInputReason.Scrub), values)
        assertEquals(listOf<Double?>(4.0), commits)
        slot("number-input-scrub-area").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, commits.size)
    }

    @Test
    fun sliderFormatsValuesWithAFunction() = runComposeUiTest {
        setContent {
            RangeSlider(defaultValue = listOf(10.0, 20.0), formatValue = { "${it.toInt()} min" }) {
                Column {
                    SliderValue { BasicText(it.text) }
                    SliderControl(Modifier.size(100.dp, 20.dp)) {
                        SliderTrack(Modifier.size(100.dp, 4.dp)) { SliderThumb(modifier = Modifier.size(10.dp)) }
                    }
                }
            }
        }
        onNodeWithText("10 min \u2013 20 min").assertExists()
        assertEquals("10 min", slot("slider-thumb").stateText())
        slot("slider-thumb").focus()
        slot("slider-thumb").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals("11 min", slot("slider-thumb").stateText())
    }
}
