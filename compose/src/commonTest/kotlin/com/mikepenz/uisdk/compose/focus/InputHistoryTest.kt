package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.text.InputHistory
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class InputHistoryTest {
    @Test
    fun arrowsRecallEntriesAndReturnToTheDraft() = runComposeUiTest {
        val field = TextFieldState("draft")
        val heard = mutableListOf<String>()
        var refuse = false
        lateinit var history: InputHistory<String>
        setContent {
            history = rememberInputHistory(
                field,
                entries = listOf("one", "two"),
                onValueChange = { text, details ->
                    heard += "${details.reason.id}:$text"
                    if (refuse) details.cancel()
                },
            )
            BasicTextField(field, Modifier.testTag("field").size(100.dp, 30.dp).inputHistory(history))
        }
        onNodeWithTag("field").requestFocus()
        onNodeWithTag("field").performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle {
            assertEquals("two", field.text.toString())
            assertEquals(3, field.selection.start)
        }
        onNodeWithTag("field").performKeyInput {
            pressKey(Key.DirectionUp)
            pressKey(Key.DirectionUp)
        }
        runOnIdle { assertEquals("one", field.text.toString()) }
        onNodeWithTag("field").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionDown)
        }
        runOnIdle {
            assertEquals("draft", field.text.toString())
            assertEquals("history-key:two", heard.first())
            refuse = true
        }
        onNodeWithTag("field").performKeyInput { pressKey(Key.DirectionUp) }
        runOnIdle { assertEquals("draft", field.text.toString()) }
    }
}
