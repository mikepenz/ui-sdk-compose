package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private val PLANS = listOf(ListOption("free", "Free"), ListOption("team", "Team"))

private fun <S> through(): PartRender<S> = { wiring, _, content -> Box(wiring, propagateMinConstraints = true) { content() } }

private val throughField: TextPartRender = { wiring, field ->
    BasicTextField(
        state = field.state,
        modifier = wiring,
        enabled = !field.disabled,
        readOnly = field.readOnly,
        inputTransformation = field.inputTransformation,
        outputTransformation = field.outputTransformation,
        keyboardOptions = field.keyboardOptions,
        onKeyboardAction = field.onKeyboardAction,
        lineLimits = field.lineLimits,
    )
}

private class Secrets {
    var revealed by mutableStateOf(0)
}

/** One screen, with every part the library's own ([own] false) or passed through an element of the app. */
@Composable
private fun Parts(own: Boolean) {
    fun <S> element(): PartRender<S>? = if (own) through() else null
    val field = if (own) throughField else null
    Column {
        Input(Modifier.size(200.dp, 24.dp), defaultValue = "Ada", render = field)
        Select(items = PLANS, defaultValue = "team", defaultOpen = true) {
            SelectTrigger(render = element()) { SelectValue(render = element()) }
            SelectContent(render = element()) {
                SelectList(render = element()) { SelectItem(it.value, render = element()) { SelectItemText(render = element()) } }
            }
        }
        PasswordInput(defaultValue = "hunter22", render = element()) {
            Row {
                PasswordInputControl(Modifier.size(200.dp, 24.dp), render = field)
                PasswordInputToggle(render = element()) { BasicText("Show") }
            }
        }
        OtpInput(defaultValue = "493817", render = element()) {
            OtpInputGroup(render = element()) {
                Row { repeat(6) { i -> OtpInputSlot(i, render = element()) { BasicText(it.slot.char?.toString().orEmpty()) } } }
            }
        }
        NumberInput(defaultValue = 3.0, render = element()) {
            Row {
                NumberInputDecrement(render = element()) { BasicText("-") }
                NumberInputControl(Modifier.size(80.dp, 24.dp), render = field)
                NumberInputIncrement(render = element()) { BasicText("+") }
            }
        }
    }
}

/** Parts whose element drops the wiring and draws its own, still below what the caller declared. */
@Composable
private fun Stray(s: Secrets) {
    Column {
        PasswordInput(defaultValue = "hunter22") {
            PasswordInputControl(render = { _, field -> BasicText("Drawn ${field.state.text}") })
            PasswordInputToggle(
                Modifier.agentConfirm("Shows the password"),
                render = { _, _, _ -> Box(Modifier.uiSlot("own-peek").clickable { s.revealed++ }) { BasicText("Peek") } },
            ) {}
        }
        OtpInput(defaultValue = "493817") {
            OtpInputGroup(render = { _, info, _ -> BasicText("Group ${info.value}") }) {}
            OtpInputSlot(0, render = { _, info, _ -> BasicText("Slot ${info.slot.char}") }) {}
        }
    }
}

/** An element of the app joins a part without changing what an agent reads or may do. */
abstract class OwnPickerPartsTest(private val via: Via) {
    @Test
    fun aPassThroughElementReadsAsThePart() = agentScenes {
        var plain = ""
        var own = ""
        scene(via, content = { Parts(own = false) }) { plain = snapshot() }
        scene(via, content = { Parts(own = true) }) { own = snapshot() }
        assertEquals(plain, own)
    }

    @Test
    fun whatAnElementDrawsStaysWithheldAndAsked(): TestResult {
        val s = Secrets()
        val asked = mutableListOf<AgentStep>()
        return agentTest(via, AgentPolicy(allow = { asked += it; true }), { Stray(s) }) {
            val screen = snapshot()
            for (secret in listOf("hunter22", "493817", "Slot 4")) assertFalse(secret in screen, screen)
            // The registry reads no text of the app's own, so the button is found by what was declared of it.
            ok(click(ref("button", "confirm")))
            assertEquals(1, s.revealed)
            assertEquals(listOf("Shows the password"), asked.map { it.confirm })
        }
    }
}

class OwnPickerPartsSemanticsTest : OwnPickerPartsTest(Via.Semantics)

class OwnPickerPartsRegistryTest : OwnPickerPartsTest(Via.Registry)
