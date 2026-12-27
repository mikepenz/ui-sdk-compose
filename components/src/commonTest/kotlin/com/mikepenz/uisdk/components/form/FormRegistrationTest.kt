package com.mikepenz.uisdk.components.form

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.autocomplete.AutocompleteReason
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.ComboboxReason
import com.mikepenz.uisdk.components.controlsupport.TEST_TODAY
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.dateinput.DateInputScope
import com.mikepenz.uisdk.components.dateinput.DateInputState
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.datepicker.DateRangePicker
import com.mikepenz.uisdk.components.datepicker.sel
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectReason
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Form registration of the list popups, the date and time fields and the color picker. */
@OptIn(ExperimentalTestApi::class)
class FormRegistrationTest {
    private val fruit: List<ListEntry<String>> = listOf(ListOption("apple", "Apple"), ListOption("cherry", "Cherry"))
    private val digits = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

    private class Submissions {
        var data: FormData? = null
        var missing: List<String>? = null
    }

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    /** Types digits into whatever segment holds focus, as a user does. */
    private fun ComposeUiTest.type(text: String) {
        text.forEach { c ->
            onAllNodes(isFocused())[0].performKeyInput { pressKey(digits[c.digitToInt()]) }
            waitForIdle()
        }
    }

    private fun ComposeUiTest.act(block: () -> Unit) {
        runOnIdle(block)
        waitForIdle()
    }

    @Composable
    private fun Host(form: FormHandle, log: Submissions, content: @Composable () -> Unit) {
        PopupHost(Modifier.fillMaxSize()) {
            Form(state = form, onSubmit = { log.data = it }, onInvalid = { log.missing = it }) { Column { content() } }
        }
    }

    @Composable
    private fun DateInputScope.Segments(info: DateInputState) {
        Row {
            info.segments.forEachIndexed { i, _ ->
                DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
            }
        }
    }

    @Test
    fun selectIsRequiredSubmittedResetAndRestored() = runComposeUiTest {
        lateinit var form: FormHandle
        val log = Submissions()
        val values = mutableListOf<Pair<List<String>, SelectReason>>()
        setContent {
            form = rememberForm()
            Host(form, log) {
                Select(fruit, name = "fruit", required = true, onValueChange = { v, d -> values += listOfNotNull(v) to d.reason }) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue() }
                    SelectContent {
                        SelectList { SelectItem(it.value, Modifier.testTag(it.value).size(100.dp, 24.dp)) { SelectItemText() } }
                    }
                }
            }
        }
        act { assertFalse(form.submit()) }
        assertEquals(listOf("fruit"), log.missing)
        assertNull(log.data)
        assertTrue(onNodeWithTag("trigger").hasFocus())

        click("trigger")
        click("cherry")
        act { assertTrue(form.submit()) }
        assertEquals(listOf<Any>("cherry"), log.data!!.getAll("fruit"))

        act { form.reset() }
        assertEquals(emptyList<String>() to SelectReason.Reset, values.last())
        act { assertNull(form.data()["fruit"]) }

        act { form.restore(mapOf("fruit" to "apple")) }
        assertEquals(listOf("apple") to SelectReason.Restore, values.last())
        act { assertEquals("apple", form.data()["fruit"]) }
    }

    @Test
    fun aControlledSelectWithoutADefaultIsLeftAloneByReset() = runComposeUiTest {
        lateinit var form: FormHandle
        val values = mutableListOf<List<String>>()
        setContent {
            form = rememberForm()
            Host(form, Submissions()) {
                Select(fruit, name = "fruit", value = Controlled("apple"), onValueChange = { v, _ -> values += listOfNotNull(v) }) {
                    SelectTrigger(Modifier.size(120.dp, 30.dp)) { SelectValue() }
                }
            }
        }
        act { form.reset() }
        assertTrue(values.isEmpty())
        act { assertEquals("apple", form.data()["fruit"]) }
    }

    @Test
    fun comboboxSubmitsItsSelectionAndResetsTheInputText() = runComposeUiTest {
        lateinit var form: FormHandle
        val log = Submissions()
        val values = mutableListOf<Pair<List<String>, ComboboxReason>>()
        val queries = mutableListOf<Pair<String, ComboboxReason>>()
        setContent {
            form = rememberForm()
            Host(form, log) {
                Field(name = "fruit") {
                    Combobox(
                        fruit,
                        defaultValue = "apple",
                        required = true,
                        onValueChange = { v, d -> values += listOfNotNull(v) to d.reason },
                        onQueryChange = { q, d -> queries += q to d.reason },
                    ) {
                        ComboboxInput(Modifier.testTag("input").size(140.dp, 30.dp))
                        ComboboxContent {
                            ComboboxList { ComboboxItem(it.value, Modifier.testTag(it.value).size(120.dp, 24.dp)) { ComboboxItemText() } }
                        }
                    }
                }
            }
        }
        click("input")
        onNodeWithTag("input").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        click("cherry")
        act { assertTrue(form.submit()) }
        assertEquals(listOf<Any>("cherry"), log.data!!.getAll("fruit"))
        assertEquals("Cherry", onNodeWithTag("input").editableText())

        act { form.reset() }
        assertEquals(listOf("apple") to ComboboxReason.Reset, values.last())
        assertEquals("Apple", onNodeWithTag("input").editableText())

        act { form.restore(mapOf("fruit" to "cherry")) }
        assertEquals(listOf("cherry") to ComboboxReason.Restore, values.last())
        assertEquals("Cherry", onNodeWithTag("input").editableText())
        // ui-sdk has no `restore` for the query: the label that follows is an imperative change.
        assertEquals("Cherry" to ComboboxReason.Imperative, queries.last())
    }

    @Test
    fun autocompleteSubmitsOnEnterResetsAndRestores() = runComposeUiTest {
        lateinit var form: FormHandle
        val log = Submissions()
        val values = mutableListOf<Pair<String, AutocompleteReason>>()
        setContent {
            form = rememberForm()
            Host(form, log) {
                Autocomplete(items = fruit, name = "q", required = true, onValueChange = { v, d -> values += v to d.reason }) {
                    AutocompleteInput(Modifier.testTag("input").size(140.dp, 30.dp))
                }
            }
        }
        act { assertFalse(form.submit()) }
        assertTrue(onNodeWithTag("input").hasFocus())

        onNodeWithTag("input").performTextInput("kiwi")
        waitForIdle()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("kiwi", log.data!!["q"])

        act { form.reset() }
        assertEquals("" to AutocompleteReason.Reset, values.last())
        assertEquals("", onNodeWithTag("input").editableText())

        act { form.restore(mapOf("q" to "fig")) }
        assertEquals("fig" to AutocompleteReason.Restore, values.last())
        assertEquals("fig", onNodeWithTag("input").editableText())
    }

    @Test
    fun autocompleteOnSubmitRunsBeforeTheFormSubmits() = runComposeUiTest {
        lateinit var form: FormHandle
        val log = Submissions()
        val order = mutableListOf<String>()
        setContent {
            form = rememberForm()
            Host(form, log) {
                Autocomplete(items = fruit, name = "q", onSubmit = { text, _ -> order += "$text:${log.data == null}" }) {
                    AutocompleteInput(Modifier.testTag("input").size(140.dp, 30.dp))
                }
            }
        }
        onNodeWithTag("input").performTextInput("kiwi")
        waitForIdle()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("kiwi:true"), order)
        assertEquals("kiwi", log.data!!["q"])
    }

    @Test
    fun autocompleteOnSubmitCanKeepTheFormFromSubmitting() = runComposeUiTest {
        val log = Submissions()
        setContent {
            Host(rememberForm(), log) {
                Autocomplete(items = fruit, name = "q", submitOnSelect = true, onSubmit = { _, event -> event.preventDefault() }) {
                    AutocompleteInput(Modifier.testTag("input").size(140.dp, 30.dp))
                }
            }
        }
        onNodeWithTag("input").performTextInput("kiwi")
        waitForIdle()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(null, log.data)
    }

    @Test
    fun datePickerIsOneControlAndHandlesResetAndRestore() = runComposeUiTest {
        lateinit var form: FormHandle
        val log = Submissions()
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        setContent {
            form = rememberForm()
            Host(form, log) {
                Field(name = "day") {
                    DatePicker(required = true, today = IsoDate(2026, 11, 1), onValueChange = { v, d -> values += v.sel() to d.reason }) {
                        Row {
                            DatePickerInput { Segments(it) }
                            DatePickerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
                        }
                    }
                }
            }
        }
        act { assertFalse(form.submit()) }
        assertEquals(listOf("day"), log.missing)

        click("seg-0")
        type("11052026")
        act { assertTrue(form.submit()) }
        assertEquals(listOf(FormEntry("day", "2026-11-05")), log.data!!.entries)

        act { form.reset() }
        assertEquals(DateSelection.Empty to DateValueReason.Reset, values.last())
        act { assertNull(form.data()["day"]) }

        act { form.restore(mapOf("day" to "2026-11-09")) }
        assertEquals(DateSelection.Single(IsoDate(2026, 11, 9)) to DateValueReason.Restore, values.last())
        act { assertEquals("2026-11-09", form.data()["day"]) }
    }

    @Test
    fun aDateRangeSubmitsBothEnds() = runComposeUiTest {
        lateinit var form: FormHandle
        setContent {
            form = rememberForm()
            Host(form, Submissions()) {
                DateRangePicker(
                    today = TEST_TODAY,
                    name = "stay",
                    defaultValue = DateRange(IsoDate(2026, 11, 2), IsoDate(2026, 11, 4)),
                ) {}
            }
        }
        act { assertEquals(listOf<Any>("2026-11-02", "2026-11-04"), form.data().getAll("stay")) }
        act { form.restore(mapOf("stay" to listOf("2026-12-01", "2026-12-03"))) }
        act { assertEquals(listOf<Any>("2026-12-01", "2026-12-03"), form.data().getAll("stay")) }
    }

    @Test
    fun dateInputBlocksWhilePartialAndResetClearsThePartialSegments() = runComposeUiTest {
        lateinit var form: FormHandle
        lateinit var info: DateInputState
        val log = Submissions()
        setContent {
            form = rememberForm()
            Host(form, log) {
                DateInput(today = TEST_TODAY, name = "born", required = true) {
                    info = it
                    Segments(it)
                }
            }
        }
        click("seg-0")
        type("11")
        act { assertFalse(form.submit()) }
        assertEquals(listOf("born"), log.missing)

        act { form.reset() }
        assertTrue(info.empty)

        click("seg-0")
        type("03072026")
        act { assertTrue(form.submit()) }
        assertEquals("2026-03-07", log.data!!["born"])

        act { form.reset() }
        assertNull(info.value)
        act { assertEquals("", form.data()["born"]) }

        act { form.restore(mapOf("born" to "2026-05-06")) }
        assertEquals(IsoDate.parse("2026-05-06")!!, info.value)
        act { form.restore(mapOf("born" to "not a date")) }
        assertEquals(IsoDate.parse("2026-05-06")!!, info.value)
    }

    @Test
    fun timeInputSubmitsResetsToItsDefaultAndRestores() = runComposeUiTest {
        lateinit var form: FormHandle
        setContent {
            form = rememberForm()
            Host(form, Submissions()) {
                TimeInput(name = "at", defaultValue = "09:30") { info ->
                    Row {
                        info.segments.forEachIndexed { i, _ ->
                            TimeInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
                        }
                    }
                }
            }
        }
        onNodeWithTag("seg-0").focus().performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        act { assertEquals("10:30", form.data()["at"]) }
        act { form.reset() }
        act { assertEquals("09:30", form.data()["at"]) }
        act { form.restore(mapOf("at" to "23:05")) }
        act { assertEquals("23:05", form.data()["at"]) }
    }

    @Test
    fun colorPickerSubmitsCssTextResetsAndRestores() = runComposeUiTest {
        lateinit var form: FormHandle
        var picked by mutableStateOf("")
        setContent {
            form = rememberForm()
            Host(form, Submissions()) {
                ColorPicker(name = "tint", defaultValue = "#ff0000", onValueChange = { v, _ -> picked = v }) {}
            }
        }
        act { assertEquals("#ff0000", form.data()["tint"]) }
        act { form.restore(mapOf("tint" to "#00ff00")) }
        assertEquals("#00ff00", picked)
        act { assertEquals("#00ff00", form.data()["tint"]) }
        act { form.reset() }
        assertEquals("#ff0000", picked)
        act { assertEquals("#ff0000", form.data()["tint"]) }
    }
}
