package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.meter.Meter
import com.mikepenz.uisdk.components.progress.Progress
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import com.mikepenz.uisdk.core.number.CheckedState
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class FieldWiringTest {
    private fun androidx.compose.ui.test.ComposeUiTest.names(slot: String): List<String>? =
        slot(slot).prop(SemanticsProperties.ContentDescription)

    @Test
    fun fieldNamesDisablesAndMarksARadioGroupNotItsRadios() = runComposeUiTest {
        setContent {
            Field(disabled = true, invalid = true) {
                Column {
                    FieldLabel(text = "Plan") { BasicText("Plan") }
                    RadioGroup<String>(defaultValue = "a") {
                        Radio("a", Modifier.size(20.dp)) {}
                    }
                    FieldDescription(text = "Billed monthly")
                    FieldError(message = "Pick one") { BasicText("Pick one") }
                }
            }
        }
        assertEquals(listOf("Plan", "Billed monthly"), names("radio-group"))
        assertEquals("Pick one", slot("radio-group").prop(SemanticsProperties.Error))
        assertEquals(true, slot("radio-group").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Disabled) != null)
        assertEquals(true, slot("radio").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Disabled) != null)
        assertEquals(null, names("radio"))
    }

    @Test
    fun pressingTheLabelFocusesTheCheckedRadio() = runComposeUiTest {
        setContent {
            Field {
                Column {
                    FieldLabel(Modifier.size(80.dp, 20.dp), text = "Speed") { BasicText("Speed") }
                    RadioGroup<String>(defaultValue = "b") {
                        Column {
                            Radio("a", Modifier.size(20.dp)) {}
                            Radio("b", Modifier.size(20.dp).semantics { testTag = "checked-b" }) {}
                        }
                    }
                }
            }
        }
        slot("field-label").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, onNodeWithTag("checked-b").hasFocus())
    }

    @Test
    fun eachRadioKeepsALabelOfItsOwn() = runComposeUiTest {
        var value: String? = null
        setContent {
            Field {
                Column {
                    FieldLabel(text = "Plan") { BasicText("Plan") }
                    RadioGroup<String>(onValueChange = { v, _ -> value = v }) {
                        Column {
                            Field {
                                FieldLabel(text = "Yearly") {
                                    Row {
                                        this@RadioGroup.Radio("yearly", Modifier.size(20.dp)) {}
                                        BasicText("Yearly", Modifier.width(60.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        assertEquals(listOf("Yearly"), names("radio"))
        onNodeWithText("Yearly").performMouseInput { click() }
        waitForIdle()
        assertEquals("yearly", value)
    }

    @Test
    fun legendNamesAGroupAndDisablesIt() = runComposeUiTest {
        setContent {
            FieldSet(disabled = true) {
                Column {
                    FieldLegend(text = "Notifications") { BasicText("Notifications") }
                    FieldDescription(text = "Email only") { BasicText("Email only") }
                    CheckboxGroup<String> {
                        Checkbox(Modifier.size(20.dp), value = "mentions") {}
                    }
                }
            }
        }
        assertEquals(listOf("Notifications", "Email only"), names("checkbox-group"))
        assertEquals(true, slot("checkbox").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun checkboxGroupInAFieldIsNamedOnce() = runComposeUiTest {
        setContent {
            Field {
                Column {
                    FieldLabel(text = "Topics") { BasicText("Topics") }
                    CheckboxGroup<String> {
                        Column {
                            Checkbox(Modifier.size(20.dp), value = "a") {}
                            Checkbox(Modifier.size(20.dp), value = "b") {}
                        }
                    }
                }
            }
        }
        assertEquals(1, onAllNodesWithContentDescription("Topics").fetchSemanticsNodes().size)
        assertEquals(listOf("Topics"), names("checkbox-group"))
    }

    @Test
    fun segmentedControlAndToggleGroupTakeTheFieldLabel() = runComposeUiTest {
        setContent {
            Column {
                Field {
                    Column {
                        FieldLabel(text = "View") { BasicText("View") }
                        SegmentedControl<String>(defaultValue = "list") {
                            SegmentedControlItem("list", Modifier.size(20.dp)) {}
                        }
                    }
                }
                Field(disabled = true) {
                    Column {
                        FieldLabel(text = "Style") { BasicText("Style") }
                        ToggleGroup<String> { Toggle("bold", Modifier.size(20.dp)) {} }
                    }
                }
            }
        }
        assertEquals(listOf("View"), names("segmented-control"))
        assertEquals(listOf("Style"), names("toggle-group"))
        assertEquals(true, slot("toggle").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun labelWrappingAControlTogglesOncePerPress() = runComposeUiTest {
        val changes = mutableListOf<CheckedState>()
        setContent {
            Field {
                FieldLabel(text = "Accept") {
                    Row {
                        Checkbox(Modifier.size(20.dp), onCheckedChange = { v, _ -> changes += v }) {}
                        BasicText("Accept", Modifier.width(60.dp))
                    }
                }
            }
        }
        assertEquals(listOf("Accept"), names("checkbox"))
        onNodeWithText("Accept").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(CheckedState.Checked), changes)
        slot("checkbox").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(CheckedState.Checked, CheckedState.Unchecked), changes)
    }

    @Test
    fun fieldLabelNamesTheSliderThumb() = runComposeUiTest {
        setContent {
            Field {
                Column {
                    FieldLabel(Modifier.size(80.dp, 20.dp), text = "Volume") { BasicText("Volume") }
                    Slider(defaultValue = 30.0) {
                        SliderControl(Modifier.size(100.dp, 20.dp)) {
                            SliderTrack(Modifier.size(100.dp, 4.dp)) {
                                SliderThumb(modifier = Modifier.size(10.dp))
                            }
                        }
                    }
                }
            }
        }
        assertEquals(listOf("Volume"), names("slider-thumb"))
        // The root keeps the name it had.
        assertEquals(listOf("Volume"), names("slider"))
        slot("field-label").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, slot("slider-thumb").hasFocus())
    }

    @Test
    fun progressAndMeterAreNamedByTheirLabelAndHideTheVisibleValue() = runComposeUiTest {
        setContent {
            Column {
                Progress(
                    value = 3.0,
                    max = 12.0,
                    getValueLabel = { v, c -> "${v?.toInt()} of 12 files, ${c.formatted}" },
                    formatValue = { "${it.toInt()}/12" },
                ) { info ->
                    Column {
                        ProgressLabel(text = "Copying") { BasicText("Copying") }
                        ProgressValue { BasicText(it.text) }
                    }
                }
                Field {
                    Column {
                        FieldLabel(text = "Storage") { BasicText("Storage") }
                        Meter(value = 40.0) { MeterValue { BasicText(it.text) } }
                    }
                }
            }
        }
        assertEquals(listOf("Copying"), names("progress"))
        assertEquals("3 of 12 files, 3/12", slot("progress").prop(SemanticsProperties.StateDescription))
        assertEquals(true, slot("progress-value").fetchSemanticsNode().config.contains(SemanticsProperties.HideFromAccessibility))
        onNodeWithText("3/12", useUnmergedTree = true).assertExists()
        assertEquals(listOf("Storage"), names("meter"))
    }

    @Test
    fun aDatePickerTriggerIsNamedAndDescribedByItsField() = runComposeUiTest {
        setContent {
            Field(invalid = true) {
                FieldLabel(text = "Birthday")
                DatePicker {
                    DatePickerTrigger(Modifier.testTag("date")) { Box(Modifier.size(30.dp)) }
                }
                FieldDescription(text = "As in your passport")
                FieldError(message = "Too young")
            }
        }
        val node = onNodeWithTag("date")
        val names = node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
        assertEquals(listOf("Birthday", "Choose date", "As in your passport").sorted(), names.sorted())
        assertEquals("Too young", node.fetchSemanticsNode().config[SemanticsProperties.Error])
    }
}
