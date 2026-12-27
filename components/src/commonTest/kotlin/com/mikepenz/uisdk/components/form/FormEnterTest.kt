package com.mikepenz.uisdk.components.form

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.switch.Switch
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class FormEnterTest {
    private fun enterSubmits(slot: String, content: @Composable () -> Unit) = runComposeUiTest {
        var submits = 0
        setContent { Form(onSubmit = { submits++ }) { content() } }
        slot(slot).focus()
        slot(slot).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(1, submits)
    }

    @Test
    fun switchSubmits() = enterSubmits("switch") { Switch { Box(Modifier.size(10.dp)) } }

    @Test
    fun checkboxSubmits() = enterSubmits("checkbox") { Checkbox(Modifier.size(10.dp)) {} }

    @Test
    fun radioSubmits() = enterSubmits("radio") { RadioGroup<String>(defaultValue = "a") { Radio("a", Modifier.size(10.dp)) {} } }

    @Test
    fun segmentedControlSubmits() = enterSubmits("segmented-control-item") {
        SegmentedControl<String>(defaultValue = "a") { SegmentedControlItem("a", Modifier.size(10.dp)) {} }
    }

    @Test
    fun ratingSubmits() = enterSubmits("rating") { Rating { RatingItem(0, Modifier.size(20.dp)) {} } }
}
