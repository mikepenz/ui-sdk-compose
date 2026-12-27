@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertFalse

private val ALLOWED = listOf("password-input", "password", "otp-input", "otp", "input")
    .flatMap { listOf("$it.setValue", "$it.clear") }
    .toSet()

/** A password and a one-time code take no named action, whatever the policy lists. */
abstract class PasswordInputActionsTest(private val via: Via) {
    @Test
    fun nothingIsOffered() = agentTest(
        via,
        AgentPolicy(actions = ALLOWED),
        content = {
            Column {
                PasswordInput(Modifier.agentLabel("Password"), defaultValue = "hunter2") {
                    PasswordInputControl(Modifier.size(100.dp, 20.dp))
                }
                OtpInput(Modifier.agentLabel("Code"), defaultValue = "123456") {
                    OtpInputGroup { Row { repeat(6) { i -> OtpInputSlot(i, Modifier.size(20.dp)) { BasicText(it.slot.char?.toString().orEmpty()) } } } }
                }
            }
        },
    ) {
        assertFalse("run=" in snapshot(), snapshot())
    }
}

class SemanticsPasswordInputActionsTest : PasswordInputActionsTest(Via.Semantics)

class RegistryPasswordInputActionsTest : PasswordInputActionsTest(Via.Registry)
