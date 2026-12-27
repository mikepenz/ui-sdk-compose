package com.mikepenz.uisdk.components.form

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.button.ButtonType
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.checkbox.CheckboxReason
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInputVisibleReason
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.number.CheckedState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FormTest {
    private fun ComposeUiTest.clickSlot(name: String, index: Int = 0) {
        onAllNodes(hasSlot(name))[index].performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun submitCollectsNamedEnabledControls() = runComposeUiTest {
        var submitted: FormData? = null
        setContent {
            Form(onSubmit = { submitted = it }) {
                Column {
                    Input(Modifier.size(100.dp, 20.dp), name = "title")
                    Field(name = "email") { Input(Modifier.size(100.dp, 20.dp), defaultValue = "a@b.c") }
                    Input(Modifier.size(100.dp, 20.dp), defaultValue = "unnamed")
                    Input(Modifier.size(100.dp, 20.dp), name = "off", disabled = true, defaultValue = "x")
                    Switch(Modifier.size(20.dp), name = "news", defaultChecked = true) {}
                    Switch(Modifier.size(20.dp), name = "ads") {}
                    Checkbox(Modifier.size(20.dp), name = "terms", value = "yes", defaultChecked = CheckedState.Checked) {}
                    CheckboxGroup(name = "topics", defaultValue = setOf("a", "b")) {
                        Column {
                            Checkbox(Modifier.size(20.dp), value = "a") {}
                            Checkbox(Modifier.size(20.dp), value = "b") {}
                        }
                    }
                    RadioGroup<String>(name = "plan", defaultValue = "pro") { Radio("pro", Modifier.size(20.dp)) {} }
                    Slider(name = "volume", defaultValue = 30.0) {}
                    NumberInput(name = "guests", defaultValue = 2.0) {}
                    NumberInput(name = "empty") {}
                    Rating(name = "stars", defaultValue = 4.0) {}
                    Button(onClick = null, modifier = Modifier.size(20.dp), type = ButtonType.Submit) { BasicText("Go") }
                }
            }
        }
        slot("button").performMouseInput { click() }
        waitForIdle()
        val data = submitted!!
        assertEquals("", data["title"])
        assertEquals("a@b.c", data["email"])
        assertEquals("on", data["news"])
        assertTrue("ads" !in data)
        assertTrue("off" !in data)
        assertEquals("yes", data["terms"])
        assertEquals(listOf<Any>("a", "b"), data.getAll("topics"))
        assertEquals("pro", data["plan"])
        assertEquals(30.0, data["volume"])
        assertEquals(2.0, data["guests"])
        assertEquals("", data["empty"])
        assertEquals(4.0, data["stars"])
        assertEquals(10, data.entries.map { it.name }.distinct().size)
    }

    @Test
    fun aMissingRequiredControlBlocksFocusesAndMarksItsField() = runComposeUiTest {
        var submits = 0
        val invalid = mutableListOf<List<String>>()
        setContent {
            Form(onSubmit = { submits++ }, onInvalid = { invalid += it }) {
                Column {
                    Field(name = "name") {
                        Column {
                            Input(Modifier.size(100.dp, 20.dp), required = true)
                            FieldError(message = "Enter a name") { BasicText("Enter a name") }
                        }
                    }
                    Field(name = "terms") { Checkbox(Modifier.size(20.dp), required = true) {} }
                    Button(onClick = {}, modifier = Modifier.size(20.dp), type = ButtonType.Submit) {}
                }
            }
        }
        slot("field-error").assertDoesNotExist()
        clickSlot("button")
        assertEquals(0, submits)
        assertEquals(listOf(listOf("name", "terms")), invalid)
        assertTrue(slot("input").hasFocus())
        slot("field-error").assertExists()
        assertEquals("Enter a name", slot("input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error))
        slot("input").performTextInput("Ada")
        waitForIdle()
        slot("field-error").assertDoesNotExist()
        clickSlot("button")
        assertEquals(0, submits)
        assertTrue(slot("checkbox").hasFocus())
        clickSlot("checkbox")
        clickSlot("button")
        assertEquals(1, submits)
    }

    @Test
    fun resetRestoresDefaultsThroughTheCallbacks() = runComposeUiTest {
        val inputReasons = mutableListOf<Pair<String, InputReason>>()
        val checks = mutableListOf<Pair<CheckedState, CheckboxReason>>()
        var controlled by mutableStateOf(CheckedState.Checked)
        var untouched by mutableStateOf("typed by the app")
        var resets = 0
        val form = arrayOfNulls<FormHandle>(1)
        setContent {
            val state = rememberForm()
            form[0] = state
            Form(state = state, onReset = { resets++ }) {
                Column {
                    Input(Modifier.size(100.dp, 20.dp), name = "a", defaultValue = "start", onValueChange = { v, d -> inputReasons += v to d.reason })
                    Checkbox(
                        Modifier.size(20.dp),
                        checked = controlled,
                        defaultChecked = CheckedState.Checked,
                        onCheckedChange = { v, d ->
                            controlled = v
                            checks += v to d.reason
                        },
                    ) {}
                    Input(Modifier.size(100.dp, 20.dp), name = "b", value = untouched, onValueChange = { v, _ -> untouched = v })
                    Slider(name = "volume", defaultValue = 30.0) {
                        SliderControl(Modifier.size(100.dp, 20.dp)) {
                            SliderTrack(Modifier.size(100.dp, 4.dp)) { SliderThumb(modifier = Modifier.size(10.dp)) }
                        }
                    }
                    Button(onClick = null, modifier = Modifier.size(20.dp), type = ButtonType.Reset) {}
                }
            }
        }
        onAllNodes(hasSlot("input"))[0].performTextReplacement("changed")
        clickSlot("checkbox")
        slot("slider-thumb").focus()
        slot("slider-thumb").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(31.0, form[0]!!.data()["volume"])
        inputReasons.clear()
        checks.clear()
        clickSlot("button")
        assertEquals(listOf("start" to InputReason.Reset), inputReasons)
        assertEquals(listOf(CheckedState.Checked to CheckboxReason.Reset), checks)
        assertEquals("start", onAllNodes(hasSlot("input"))[0].editableText())
        assertEquals("typed by the app", untouched)
        assertEquals(30.0, form[0]!!.data()["volume"])
        assertEquals(1, resets)
    }

    @Test
    fun enterSubmitsAndHidesThePassword() = runComposeUiTest {
        var submitted: FormData? = null
        val visibility = mutableListOf<Pair<Boolean, PasswordInputVisibleReason>>()
        setContent {
            Form(onSubmit = { submitted = it }) {
                PasswordInput(name = "password", defaultVisible = true, onVisibleChange = { v, d -> visibility += v to d.reason }) {
                    PasswordInputControl(Modifier.size(100.dp, 20.dp))
                }
            }
        }
        slot("password-input-control").performTextInput("hunter2")
        slot("password-input-control").focus()
        slot("password-input-control").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("hunter2", submitted?.get("password"))
        assertEquals(listOf(false to PasswordInputVisibleReason.FormSubmit), visibility)
    }

    @Test
    fun restoreWritesSavedValues() = runComposeUiTest {
        val form = arrayOfNulls<FormHandle>(1)
        val checks = mutableListOf<CheckboxReason>()
        setContent {
            val state = rememberForm()
            form[0] = state
            Form(state = state) {
                Column {
                    Input(Modifier.size(100.dp, 20.dp), name = "title")
                    Checkbox(Modifier.size(20.dp), name = "news", onCheckedChange = { _, d -> checks += d.reason }) {}
                    CheckboxGroup<String>(name = "topics") {
                        Column {
                            Checkbox(Modifier.size(20.dp), value = "a") {}
                            Checkbox(Modifier.size(20.dp), value = "b") {}
                        }
                    }
                    NumberInput(name = "guests") {}
                    FormControlEffect(values = { emptyList() }, name = "custom")
                    Box(Modifier.size(1.dp))
                }
            }
        }
        runOnIdle { form[0]!!.restore(mapOf("title" to "Draft", "news" to true, "topics" to listOf("b"), "guests" to 3.0)) }
        waitForIdle()
        val data = form[0]!!.data()
        assertEquals("Draft", data["title"])
        assertEquals("on", data["news"])
        assertEquals(listOf<Any>("b"), data.getAll("topics"))
        assertEquals(3.0, data["guests"])
        assertNull(data["custom"])
        assertEquals(listOf(CheckboxReason.Restore), checks)
    }

    @Test
    fun anInvalidOrPartlyTypedDateBlocksTheForm() = runComposeUiTest {
        var submits = 0
        val invalid = mutableListOf<List<String>>()
        val form = FormHandle()
        var value by mutableStateOf<IsoDate?>(null)
        setContent {
            Form(state = form, onSubmit = { submits++ }, onInvalid = { invalid += it }) {
                DateInput(name = "when", value = Controlled(value), max = IsoDate.parse("2026-01-01")!!) { Box(Modifier.size(1.dp)) }
                TimeInput(name = "at", defaultValue = "08:00", min = "09:00") { Box(Modifier.size(1.dp)) }
            }
        }
        value = IsoDate.parse("2026-05-05")!!
        waitForIdle()
        runOnIdle { form.submit() }
        assertEquals(0, submits)
        assertEquals(listOf(listOf("when", "at")), invalid)
    }
}
