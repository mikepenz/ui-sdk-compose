package com.mikepenz.uisdk.components.otpinput

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.fileinput.FileInputReason
import com.mikepenz.uisdk.components.fileinput.FileInputTrigger
import com.mikepenz.uisdk.components.fileinput.rememberFileInputController
import com.mikepenz.uisdk.components.listpopup.ownElement
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OwnCodePartsTest {
    @Test
    fun ownSlotsOfAOneTimeCodeShowWhatIsTyped() = runComposeUiTest {
        var code = ""
        setContent {
            OtpInput(maxLength = 4, onValueChange = { v, _ -> code = v }, render = ownElement("root")) {
                Column {
                    OtpInputSlot(0, Modifier.size(20.dp), render = ownElement("slot")) { BasicText(api.value) }
                    OtpInputSeparator(Modifier.size(5.dp), render = ownElement("separator"))
                    OtpInputGroup(render = ownElement("group")) { BasicText(it.value) }
                }
            }
        }
        onNodeWithTag("slot", useUnmergedTree = true).performMouseInput { click() }
        onNode(hasSlot("otp-input")).performTextInput("12")
        assertEquals("12", code)
        onNodeWithTag("separator", useUnmergedTree = true).assertExists()
        onNodeWithTag("group", useUnmergedTree = true).assertExists()
    }

    @Test
    fun anOwnTokenAndItsRemoveJoinTheInput() = runComposeUiTest {
        val reasons = mutableListOf<TokenInputReason>()
        setContent {
            TokenInput(
                defaultValue = listOf(TokenInputItem.Chip(Token("person", "ada", "Ada", key = "t1"))),
                onValueChange = { _, d -> reasons += d.reason },
                render = ownElement("root"),
            ) {
                TokenInputEditor(renderText = { BasicText(it.text) }) { info ->
                    TokenInputToken(render = ownElement("token")) {
                        Row {
                            BasicText("${it.token.label} of ${api.value.size}")
                            TokenInputTokenRemove(render = ownElement("remove")) { BasicText("x") }
                        }
                    }
                }
            }
        }
        onNodeWithTag("remove", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(TokenInputReason.RemovePress), reasons)
    }

    @Test
    fun ownPartsOfAFileInputOpenAndRemove() = runComposeUiTest {
        val reasons = mutableListOf<FileInputReason>()
        var requests = 0
        setContent {
            val controller = rememberFileInputController()
            Column {
                FileInput(
                    defaultValue = listOf(FileEntry("a.txt", 1), FileEntry("b.txt", 2)),
                    controller = controller,
                    onRequestFiles = { requests++ },
                    onValueChange = { _, d -> reasons += d.reason },
                    render = { wiring, _, content -> Column(wiring) { content() } },
                ) {
                    FileInputTrigger(render = ownElement("trigger")) { BasicText("add") }
                    FileInputDropzone(render = ownElement("zone")) { BasicText("drop") }
                    FileInputList(render = ownElement("list")) { files ->
                        Column {
                            files.forEachIndexed { index, file ->
                                FileInputItem(file, index, render = ownElement(file.name)) {
                                    Row {
                                        BasicText("${file.name} ${api.value.size}")
                                        FileInputItemRemove(render = ownElement("remove-${file.name}")) { BasicText("x") }
                                    }
                                }
                            }
                        }
                    }
                }
                FileInputTrigger(controller, render = ownElement("outside")) { BasicText("add too") }
            }
        }
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, requests)
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(2, requests)
        onNodeWithTag("remove-a.txt").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(FileInputReason.RemovePress), reasons)
        onNodeWithTag("b.txt").focus()
        press(Key.Delete)
        assertEquals(2, reasons.size)
    }
}
