@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertFalse

private const val TYPED = "4289137"

/** What a person typed into a secret field is in no reply of the bridge: not a snapshot, a query, `set` or `expect`. */
abstract class TypedSecretTest(private val via: Via) {
    private val field = Modifier.size(100.dp, 20.dp)

    private fun neverTold(content: @Composable () -> Unit, typed: String = TYPED) = agentTest(via, content = content) {
        test.onNode(hasSetTextAction()).performClick()
        test.onNode(hasSetTextAction()).performTextInput(typed)
        val ref = snapshot().lines().first { "Secret" in it }.trim().substringBefore(' ')
        // `expect` first: a step reads the screen as it is after the typing.
        val told = mutableListOf(act(step(ref, "expect", str("wrong"))).text)
        told += snapshot()
        told += query("{}")
        told += query("{\"text\":\"${typed.take(4)}\"}")
        told += act(set(ref, str("other"))).text
        assertFalse(told.any { typed in it }, told.joinToString("\n--\n"))
    }

    private fun keyboard(type: KeyboardType) = KeyboardOptions(keyboardType = type)

    @Test
    fun aPasswordKeyboardInput() = neverTold({ Input(field.agentLabel("Secret"), keyboardOptions = keyboard(KeyboardType.Password)) })

    @Test
    fun aNumberPasswordKeyboardInput() =
        neverTold({ Input(field.agentLabel("Secret"), keyboardOptions = keyboard(KeyboardType.NumberPassword)) })

    @Test
    fun aMultilinePasswordKeyboardInput() =
        neverTold({ Input(field.agentLabel("Secret"), multiline = true, keyboardOptions = keyboard(KeyboardType.Password)) })

    @Test
    fun aPasswordKeyboardInputTheAppDraws() = neverTold({
        Input(
            field.agentLabel("Secret"),
            keyboardOptions = keyboard(KeyboardType.Password),
            render = { wiring, text ->
                BasicTextField(text.state, wiring, keyboardOptions = text.keyboardOptions, lineLimits = text.lineLimits)
                BasicText(text.state.text.toString())
            },
        )
    })

    @Test
    fun aPasswordInput() = neverTold({ PasswordInput(Modifier.agentLabel("Secret")) { PasswordInputControl(field) } })

    @Test
    fun aRevealedPasswordInput() =
        neverTold({ PasswordInput(Modifier.agentLabel("Secret"), defaultVisible = true) { PasswordInputControl(field) } })

    @Test
    fun aRevealedPasswordInputTheAppDraws() = neverTold({
        PasswordInput(Modifier.agentLabel("Secret"), defaultVisible = true) {
            PasswordInputControl(
                field,
                render = { wiring, text ->
                    BasicTextField(text.state, wiring, keyboardOptions = text.keyboardOptions, lineLimits = text.lineLimits)
                    BasicText(text.state.text.toString())
                },
            )
        }
    })

    @Test
    fun anOtpInput() = neverTold(
        {
            OtpInput(Modifier.agentLabel("Secret"), maxLength = 7) {
                OtpInputGroup {
                    Row { repeat(7) { i -> OtpInputSlot(i, Modifier.size(20.dp)) { BasicText(it.slot.char?.toString().orEmpty()) } } }
                }
            }
        },
    )
}

class SemanticsTypedSecretTest : TypedSecretTest(Via.Semantics)

class RegistryTypedSecretTest : TypedSecretTest(Via.Registry)
