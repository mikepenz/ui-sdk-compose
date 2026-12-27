@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.passwordinput

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.components.otpinput.OtpInput
import kotlin.test.Test
import kotlin.test.assertEquals

class NoAgentActionsTest {
    /** Secrets take no named action, and neither do the parts that only hold or name a control. */
    @Test
    fun secretInputsFieldsFormsAndLabelsDeclareNone() = runComposeUiTest {
        setContent {
            Form {
                Column {
                    Field(name = "password") {
                        FieldLabel(text = "Password") { BasicText("Password") }
                        PasswordInput(defaultValue = "hunter2") {
                            Row {
                                PasswordInputControl(Modifier.size(100.dp, 20.dp))
                                PasswordInputToggle { BasicText("Show") }
                            }
                        }
                        FieldDescription(text = "At least 8 characters") { BasicText("At least 8 characters") }
                    }
                    Field(name = "code") {
                        OtpInput(defaultValue = "123456") {
                            OtpInputGroup { Row { repeat(6) { i -> OtpInputSlot(i, Modifier.size(20.dp)) { BasicText(it.slot.char?.toString().orEmpty()) } } } }
                        }
                    }
                    Field { FieldLabel(text = "Name") { BasicText("Name") } }
                }
            }
        }
        assertEquals(emptyMap(), declarations())
    }
}
