package com.mikepenz.uisdk.components.segmentedcontrol

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.form.FormHandle
import com.mikepenz.uisdk.components.form.rememberForm
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SegmentedControlFormResetTest {
    @Test
    fun aResetClearsAnUncontrolledChoiceWithoutDefault() = runComposeUiTest {
        lateinit var form: FormHandle
        val changes = mutableListOf<Pair<String?, SegmentedControlReason>>()
        setContent {
            form = rememberForm()
            Form(state = form) {
                SegmentedControl<String>(onValueChange = { value, details -> changes += value to details.reason }) {
                    SegmentedControlItem("a", Modifier.size(20.dp).testTag("a")) { BasicText("a") }
                }
            }
        }
        onNodeWithTag("a").performMouseInput { click() }
        waitForIdle()
        runOnIdle { form.reset() }
        waitForIdle()
        assertEquals(listOf("a", null), changes.map { it.first })
        assertEquals(SegmentedControlReason.Reset, changes.last().second)
    }
}
