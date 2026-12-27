package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.core.token.SubmitShortcut
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class InputMultilineTest {
    @Test
    fun enterInsertsANewlineByDefault() = runComposeUiTest {
        setContent { Input(multiline = true, modifier = Modifier.size(100.dp, 80.dp), defaultValue = "a") }
        slot("input").focus()
        slot("input").performKeyInput { pressKey(Key.Enter) }
        assertEquals("a\n", slot("input").editableText())
    }

    @Test
    fun enterShortcutSubmitsAndShiftEnterInsertsANewline() = runComposeUiTest {
        val submitted = mutableListOf<String>()
        setContent {
            Input(multiline = true, modifier = Modifier.size(100.dp, 80.dp), defaultValue = "hi", submitShortcut = SubmitShortcut.Enter, onSubmit = { submitted += it })
        }
        slot("input").focus()
        slot("input").performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf("hi"), submitted)
        assertEquals("hi", slot("input").editableText())
        slot("input").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.Enter)
            keyUp(Key.ShiftLeft)
        }
        assertEquals(listOf("hi"), submitted)
        assertEquals("hi\n", slot("input").editableText())
    }

    @Test
    fun modEnterSubmitsOnlyWithTheModifier() = runComposeUiTest {
        val submitted = mutableListOf<String>()
        setContent {
            Input(multiline = true, modifier = Modifier.size(100.dp, 80.dp), defaultValue = "x", submitShortcut = SubmitShortcut.ModEnter, onSubmit = { submitted += it })
        }
        slot("input").focus()
        slot("input").performKeyInput { pressKey(Key.Enter) }
        assertEquals(emptyList(), submitted)
        assertEquals("x\n", slot("input").editableText())
        slot("input").performKeyInput {
            keyDown(Key.CtrlLeft)
            pressKey(Key.Enter)
            keyUp(Key.CtrlLeft)
        }
        assertEquals(listOf("x\n"), submitted)
    }

    @Test
    fun typingReportsTheValueProtocol() = runComposeUiTest {
        val calls = mutableListOf<String>()
        setContent { Input(multiline = true, modifier = Modifier.size(100.dp, 80.dp), onValueChange = { v, _ -> calls += v }) }
        slot("input").performTextInput("line1\nline2")
        assertEquals("line1\nline2", slot("input").editableText())
        assertEquals("line1\nline2", calls.last())
    }

    @Test
    fun escapeDoesNotClearAMultilineField() = runComposeUiTest {
        setContent { Input(multiline = true, modifier = Modifier.size(100.dp, 80.dp), defaultValue = "abc") }
        slot("input").focus()
        slot("input").performKeyInput { pressKey(Key.Escape) }
        assertEquals("abc", slot("input").editableText())
    }
}
