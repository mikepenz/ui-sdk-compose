package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.datepicker.DateRangePicker
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertTrue

/** `invalid = true` reaches the `error` semantics of every validatable control. */
@OptIn(ExperimentalTestApi::class)
class InvalidControlsTest {
    private val items = listOf(ListOption("a", "Apple"))

    private fun check(content: @Composable () -> Unit) = runComposeUiTest {
        setContent { PopupHost { content() } }
        waitForIdle()
        val errors = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error), useUnmergedTree = true)
        assertTrue(errors.fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun radioGroup() = check { RadioGroup<String>(invalid = true) { BasicText("x") } }

    @Test
    fun segmentedControl() = check { SegmentedControl<String>(invalid = true) { BasicText("x") } }

    @Test
    fun checkboxGroup() = check { CheckboxGroup<String>(invalid = true) { BasicText("x") } }

    @Test
    fun slider() = check { Slider(Modifier.size(100.dp, 20.dp), invalid = true) { SliderThumb(modifier = Modifier.size(20.dp)) } }

    @Test
    fun rating() = check { Rating(invalid = true) { BasicText("x") } }

    @Test
    fun numberInput() = check { NumberInput(invalid = true) { NumberInputControl() } }

    @Test
    fun dateInput() = check { DateInput(invalid = true) { DateInputSegment(0, Modifier.size(20.dp)) {} } }

    @Test
    fun passwordInput() = check { PasswordInput(invalid = true) { PasswordInputControl() } }

    @Test
    fun fileInput() = check { FileInput(invalid = true) { FileInputTrigger(Modifier.size(20.dp)) {} } }

    @Test
    fun colorPicker() = check { ColorPicker(invalid = true) { BasicText("x") } }

    @Test
    fun datePicker() = check { DatePicker(invalid = true) { DatePickerTrigger(Modifier.size(20.dp)) {} } }

    @Test
    fun dateRangePicker() = check { DateRangePicker(invalid = true) { DatePickerTrigger(Modifier.size(20.dp)) {} } }

    @Test
    fun select() = check { Select(items, invalid = true) { SelectTrigger(Modifier.size(20.dp)) {} } }

    @Test
    fun combobox() = check { Combobox(items, invalid = true) { ComboboxInput() } }

    @Test
    fun autocomplete() = check { Autocomplete(items, invalid = true) { AutocompleteInput() } }
}
