package com.mikepenz.uisdk.components.passwordinput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.input.InputReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PasswordInputTest {
    @androidx.compose.runtime.Composable
    private fun PasswordInputScope.Parts(onSubmit: ((String) -> Unit)? = null) {
        Column {
            PasswordInputControl(Modifier.size(100.dp, 30.dp), onSubmit = onSubmit)
            PasswordInputToggle(Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.shown(): String? =
        slot("password-input-control").prop(SemanticsProperties.EditableText)?.text

    @Test
    fun textIsMaskedUntilToggled() = runComposeUiTest {
        val visibility = mutableListOf<Pair<Boolean, PasswordInputVisibleReason>>()
        setContent { PasswordInput(onVisibleChange = { v, d -> visibility += v to d.reason }) { Parts() } }
        slot("password-input-control").performTextInput("secret")
        assertEquals("\u2022".repeat(6), shown())
        slot("password-input-toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals("secret", shown())
        assertEquals(ToggleableState.On, slot("password-input-toggle").prop(SemanticsProperties.ToggleableState))
        slot("password-input-toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals("\u2022".repeat(6), shown())
        assertEquals(listOf(true to PasswordInputVisibleReason.TogglePress, false to PasswordInputVisibleReason.TogglePress), visibility)
    }

    @Test
    fun toggleRespondsToEnterAndSpaceButFieldEnterSubmits() = runComposeUiTest {
        var submitted = 0
        setContent { PasswordInput(defaultValue = "pw") { Parts(onSubmit = { _ -> submitted++ }) } }
        slot("password-input-toggle").focus()
        slot("password-input-toggle").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("pw", shown())
        slot("password-input-toggle").performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertEquals("\u2022\u2022", shown())
        slot("password-input-control").focus()
        slot("password-input-control").performKeyInput { pressKey(Key.Enter) }
        assertEquals(1, submitted)
        assertEquals("\u2022\u2022", shown())
    }

    @Test
    fun valueProtocolAndControlledVisibility() = runComposeUiTest {
        var visible by mutableStateOf(false)
        val values = mutableListOf<Pair<String, InputReason>>()
        setContent {
            PasswordInput(
                visible = visible,
                onVisibleChange = { v, _ -> visible = v },
                onValueChange = { v, d -> values += v to d.reason },
            ) { Parts() }
        }
        slot("password-input-control").performTextInput("ab")
        assertEquals(listOf("ab" to InputReason.InputChange), values)
        slot("password-input-toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, visible)
        assertEquals("ab", shown())
        visible = false
        waitForIdle()
        assertEquals("\u2022\u2022", shown())
    }

    @Test
    fun cancelKeepsTheMaskVisibility() = runComposeUiTest {
        setContent { PasswordInput(onVisibleChange = { _, d -> d.cancel() }, defaultValue = "x") { Parts() } }
        slot("password-input-toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals("\u2022", shown())
    }

    @Test
    fun disabledTogglesNothingAndControllerReportsReasons() = runComposeUiTest {
        val reasons = mutableListOf<PasswordInputVisibleReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<PasswordInputApi>>()
        setContent {
            val c = rememberPasswordInputController()
            apis += c
            PasswordInput(controller = c, defaultValue = "pw", onVisibleChange = { _, d -> reasons += d.reason }) { Parts() }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.setVisible(true, PasswordInputVisibleReason.PageHide) })
        assertEquals(true, apis.last().call { it.isVisible })
        assertEquals(true, apis.last().call { it.setVisible(false) })
        assertEquals(true, apis.last().call { it.setValue("new") })
        assertEquals("new", apis.last().call { it.value })
        assertEquals(true, apis.last().call { it.clear() })
        runOnIdle { apis.last().call { it.focus() } } // focus moves on the UI thread only
        assertEquals(listOf(PasswordInputVisibleReason.PageHide, PasswordInputVisibleReason.Imperative), reasons)
    }

    @Test
    fun disabledPasswordIgnoresToggle() = runComposeUiTest {
        setContent { PasswordInput(defaultValue = "pw", disabled = true) { Parts() } }
        slot("password-input-toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals("\u2022\u2022", shown())
    }

    @Test
    fun controllerFocusMovesFocusToTheField() = runComposeUiTest {
        lateinit var controller: com.mikepenz.uisdk.core.change.Controller<PasswordInputApi>
        setContent {
            controller = rememberPasswordInputController()
            PasswordInput(controller = controller) { Parts() }
        }
        slot("password-input-control").assertIsNotFocused()
        runOnIdle { controller.call { it.focus() } } // focus moves on the UI thread only
        waitForIdle()
        slot("password-input-control").assertIsFocused()
    }

    @Test
    fun pointerPressOnTheToggleFocusesTheField() = runComposeUiTest {
        setContent { PasswordInput { Parts() } }
        slot("password-input-toggle").performMouseInput { click() }
        waitForIdle()
        assertTrue(slot("password-input-control").hasFocus())
    }
}
