package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.button.ButtonType
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test

// region p6-form-pickers
@Composable
fun P6FormPickers() {
    var sent by remember { mutableStateOf("") }
    Form(onSubmit = { sent = "${it["room"]} at ${it["start"]}" }) {
        Column {
            Select(listOf(ListOption("blue", "Blue room")), name = "room", defaultValue = "blue") {
                SelectTrigger(Modifier.size(160.dp, 24.dp)) { SelectValue() }
                SelectContent { SelectList { SelectItem(it.value) { SelectItemText() } } }
            }
            TimeInput(name = "start", defaultValue = "09:30", required = true) { info ->
                Row {
                    info.segments.forEachIndexed { index, _ ->
                        TimeInputSegment(index) { BasicText(it.segment.text) }
                    }
                }
            }
            Button(onClick = null, type = ButtonType.Submit) { BasicText("Book") }
            BasicText(sent)
        }
    }
}
// endregion p6-form-pickers

@OptIn(ExperimentalTestApi::class)
class SnippetsP6Test {
    @Test
    fun formPickersSubmitTheirValues() = runComposeUiTest {
        setContent { PopupHost(Modifier.fillMaxSize()) { Box { P6FormPickers() } } }
        onNodeWithText("Book").performMouseInput { click() }
        waitForIdle()
        onNodeWithText("blue at 09:30").assertExists()
    }
}
