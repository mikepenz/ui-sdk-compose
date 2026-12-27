package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.listpopup.ownElement
import com.mikepenz.uisdk.components.listpopup.ownField
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.listpopup.withheld
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OwnInputPartsTest {
    @Test
    fun anOwnFieldIsTheFieldOfTheInput() = runComposeUiTest {
        val values = mutableListOf<Pair<String, InputReason>>()
        setContent {
            InputGroup(render = ownElement("group")) {
                Input(
                    Modifier.size(100.dp, 24.dp),
                    onValueChange = { v, d -> values += v to d.reason },
                    render = ownField("input"),
                )
                InputClear(render = ownElement("clear")) { BasicText("x") }
            }
        }
        assertEquals("input-group", onNodeWithTag("group").prop(UiSlotKey))
        assertEquals("input", onNodeWithTag("input").prop(UiSlotKey))
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("ab")
        assertEquals("ab" to InputReason.InputChange, values.last())
        press(Key.Escape)
        assertEquals("" to InputReason.ClearPress, values.last())
        onNodeWithTag("input").performTextInput("cd")
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals("" to InputReason.ClearPress, values.last())
        assertEquals("", onNodeWithTag("input").editableText())
    }

    @Test
    fun anOwnFieldOfATextareaKeepsItsLinesAndItsMarks() = runComposeUiTest {
        setContent {
            Input(multiline = true, modifier = Modifier.agentSecret(), defaultValue = "a", render = ownField("area"))
            Input(
                Modifier.agentSecret(),
                render = { _, _ -> Box(Modifier.testTag("stray")) { BasicText("own") } },
            )
        }
        assertEquals("input", onNodeWithTag("area").prop(UiSlotKey))
        onNodeWithTag("area").performMouseInput { click() }
        press(Key.Enter)
        assertEquals(2, onNodeWithTag("area").editableText()?.length)
        onNodeWithTag("area").assert(withheld)
        onNodeWithTag("stray", useUnmergedTree = true).assert(withheld)
    }
}
