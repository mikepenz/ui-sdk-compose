package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.FormData
import com.mikepenz.uisdk.components.form.FormEntry
import com.mikepenz.uisdk.components.form.FormHandle
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FieldValidateTest {
    private val mail: (FieldValue) -> String? = { if ("@" in it.text) null else "Enter an email" }

    private fun ComposeUiTest.type(text: String) {
        slot("input").performTextReplacement(text)
        waitForIdle()
    }

    private fun ComposeUiTest.errors(): Int = onAllNodes(hasSlot("field-error")).fetchSemanticsNodes().size

    private fun ComposeUiTest.message(text: String) = onNode(hasText(text)).assertExists()

    @Test
    fun formBlocksAndShowsTheMessageAfterSubmit() = runComposeUiTest {
        val form = FormHandle()
        var submitted: FormData? = null
        var invalid = emptyList<String>()
        setContent {
            Form(state = form, onSubmit = { submitted = it }, onInvalid = { invalid = it }) {
                Field(name = "email", validate = mail) {
                    Column {
                        Input(Modifier.size(100.dp, 20.dp))
                        FieldError()
                    }
                }
            }
        }
        type("a")
        assertEquals(0, errors())
        assertFalse(runOnIdle { form.submit() })
        waitForIdle()
        assertEquals(listOf("email"), invalid)
        assertNull(submitted)
        message("Enter an email")
        type("a@b")
        assertEquals(0, errors())
        assertTrue(runOnIdle { form.submit() })
        assertEquals("a@b", submitted?.text("email"))
    }

    @Test
    fun controlledValueIsValidated() = runComposeUiTest {
        val form = FormHandle()
        var value by mutableStateOf("x")
        setContent {
            Form(state = form) {
                Field(validate = mail) {
                    Column {
                        Input(Modifier.size(100.dp, 20.dp), value = value)
                        FieldError()
                    }
                }
            }
        }
        assertFalse(runOnIdle { form.submit() })
        waitForIdle()
        message("Enter an email")
        value = "a@b"
        waitForIdle()
        assertEquals(0, errors())
        assertTrue(runOnIdle { form.submit() })
    }

    @Test
    fun ownControlIsValidated() = runComposeUiTest {
        val form = FormHandle()
        var count by mutableStateOf(0.0)
        setContent {
            Form(state = form) {
                Field(validate = { if ((it.number ?: 0.0) > 1) null else "Too few" }) {
                    Column {
                        FormControlEffect(values = { listOf(count) })
                        Box(Modifier.size(20.dp).fieldControl().focusTarget())
                        FieldError()
                    }
                }
            }
        }
        assertFalse(runOnIdle { form.submit() })
        waitForIdle()
        message("Too few")
        count = 2.0
        waitForIdle()
        assertEquals(0, errors())
    }

    @Test
    fun withoutAFormTheErrorShowsOnceFocusLeft() = runComposeUiTest {
        setContent {
            Column {
                Field(validate = mail) {
                    Column {
                        Input(Modifier.size(100.dp, 20.dp))
                        FieldError()
                    }
                }
                val other = remember { FocusRequester() }
                Box(Modifier.size(20.dp).uiSlot("other").focusRequester(other).focusTarget().pointerInput(Unit) { detectTapGestures { other.requestFocus() } })
            }
        }
        type("a")
        assertEquals(0, errors())
        slot("other").performMouseInput { click() }
        waitForIdle()
        message("Enter an email")
    }

    @Test
    fun formDataReadsByType() {
        val data = FormData(
            listOf(FormEntry("n", 2.0), FormEntry("on", "on"), FormEntry("d", "2026-01-02"), FormEntry("t", "a"), FormEntry("t", "b")),
        )
        assertEquals(2.0, data.number("n"))
        assertNull(data.text("n"))
        assertTrue(data.checked("on"))
        assertFalse(data.checked("off"))
        assertEquals(IsoDate(2026, 1, 2), data.date("d"))
        assertEquals(listOf("a", "b"), data.texts("t"))
    }

    @Test
    fun aRequiredEmptyFieldSaysSoWithoutAMessageOfItsOwn() = runComposeUiTest {
        val form = FormHandle()
        setContent {
            Form(state = form) {
                Field(name = "name") {
                    Column {
                        Input(Modifier.size(100.dp, 20.dp), required = true)
                        FieldError()
                    }
                }
            }
        }
        assertFalse(runOnIdle { form.submit() })
        waitForIdle()
        message("This field is required")
    }
}
