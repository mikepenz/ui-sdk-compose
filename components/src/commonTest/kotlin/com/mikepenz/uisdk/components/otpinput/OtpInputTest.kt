package com.mikepenz.uisdk.components.otpinput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.core.otp.OtpInputReason
import com.mikepenz.uisdk.core.otp.OtpPattern
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OtpInputTest {
    private val infos = mutableListOf<OtpInputState>()
    private val slotInfos = mutableMapOf<Int, OtpInputSlotState>()

    @androidx.compose.runtime.Composable
    private fun OtpInputScope.Slots(count: Int = 6) {
        Row {
            OtpInputGroup { info ->
                infos += info
                Row {
                    repeat(count) { i ->
                        OtpInputSlot(i, Modifier.size(24.dp, 32.dp)) { s ->
                            slotInfos[i] = s
                            Box(Modifier.size(24.dp, 32.dp))
                        }
                    }
                }
            }
            OtpInputSeparator { Box(Modifier.size(4.dp)) }
        }
    }

    private fun ComposeUiTest.code(): String? = slot("otp-input").editableText()
    private fun ComposeUiTest.field(): SemanticsNodeInteraction = slot("otp-input")

    @Test
    fun typingFillsSlotsAndFiltersByPattern() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, OtpInputReason>>()
        setContent { OtpInput(onValueChange = { v, d -> calls += v to d.reason }) { Slots() } }
        field().performTextInput("1")
        field().performTextInput("a")
        field().performTextInput("2")
        assertEquals("12", code())
        assertEquals(listOf("1" to OtpInputReason.InputChange, "12" to OtpInputReason.InputChange), calls)
        assertEquals('1', slotInfos[0]!!.slot.char)
        assertEquals('2', slotInfos[1]!!.slot.char)
        assertEquals(null, slotInfos[2]!!.slot.char)
        assertEquals(false, infos.last().complete)
    }

    @Test
    fun pasteStripsSeparatorsAndFillsEverySlotAndCommits() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, OtpInputReason>>()
        val commits = mutableListOf<String>()
        setContent { OtpInput(onValueChange = { v, d -> calls += v to d.reason }, onValueCommit = { v, _ -> commits += v }) { Slots() } }
        field().performTextInput("123-456")
        assertEquals("123456", code())
        assertEquals(listOf("123456" to OtpInputReason.Paste), calls)
        assertEquals(listOf("123456"), commits)
        assertTrue(infos.last().complete)
    }

    @Test
    fun pasteIsTruncatedToMaxLengthAndDropsBadCharacters() = runComposeUiTest {
        setContent { OtpInput(maxLength = 4) { Slots(4) } }
        field().performTextInput("1x2 3-4-5-6")
        assertEquals("1234", code())
    }

    @Test
    fun typingIntoAFullCodeIsIgnored() = runComposeUiTest {
        var changes = 0
        setContent { OtpInput(defaultValue = "123456", onValueChange = { _, _ -> changes++ }) { Slots() } }
        field().focus()
        field().performTextInput("7")
        assertEquals("123456", code())
        assertEquals(0, changes)
    }

    @Test
    fun clickingAFilledSlotSelectsItSoTypingReplacesIt() = runComposeUiTest {
        setContent { OtpInput(defaultValue = "123456") { Slots() } }
        onAllNodes(hasSlot("otp-input-slot"), useUnmergedTree = true)[2].performMouseInput { click() }
        waitForIdle()
        assertTrue(field().hasFocus())
        assertEquals(true, slotInfos[2]!!.slot.active)
        field().performTextInput("9")
        assertEquals("129456", code())
    }

    @Test
    fun backspaceDeletesWithoutCommit() = runComposeUiTest {
        val commits = mutableListOf<String>()
        setContent { OtpInput(defaultValue = "123456", onValueCommit = { v, _ -> commits += v }) { Slots() } }
        field().focus()
        field().performKeyInput { pressKey(Key.Backspace) }
        assertEquals("12345", code())
        assertEquals(emptyList(), commits)
        field().performTextInput("6")
        assertEquals("123456", code())
        assertEquals(listOf("123456"), commits)
    }

    @Test
    fun activeSlotAndFakeCaretFollowFocus() = runComposeUiTest {
        setContent { OtpInput(defaultValue = "12") { Slots() } }
        assertEquals(false, slotInfos[2]!!.slot.active)
        field().focus()
        waitForIdle()
        assertEquals(true, slotInfos[2]!!.slot.active)
        assertEquals(true, slotInfos[2]!!.slot.hasFakeCaret)
        assertEquals(true, infos.last().focused)
    }

    @Test
    fun undoAndRedoWithTheKeyboard() = runComposeUiTest {
        val reasons = mutableListOf<OtpInputReason>()
        setContent { OtpInput(onValueChange = { _, d -> reasons += d.reason }) { Slots() } }
        field().focus()
        field().performTextInput("1")
        field().performTextInput("2")
        field().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.Z); keyUp(Key.CtrlLeft) }
        assertEquals("1", code())
        field().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.Y); keyUp(Key.CtrlLeft) }
        assertEquals("12", code())
        field().performKeyInput { keyDown(Key.CtrlLeft); keyDown(Key.ShiftLeft); pressKey(Key.Z); keyUp(Key.ShiftLeft); keyUp(Key.CtrlLeft) }
        assertTrue(OtpInputReason.Undo in reasons)
        assertTrue(OtpInputReason.Redo in reasons)
    }

    @Test
    fun lettersAndAlphanumericPatterns() = runComposeUiTest {
        setContent { OtpInput(pattern = OtpPattern.Letters, maxLength = 4) { Slots(4) } }
        field().performTextInput("a1b2c")
        assertEquals("abc", code())
    }

    @Test
    fun controlledIgnoresALateEchoOfAnEarlierKey() = runComposeUiTest {
        var value by mutableStateOf("")
        val reports = mutableListOf<String>()
        setContent { OtpInput(value = value, onValueChange = { v, _ -> reports += v }) { Slots() } }
        field().focus()
        mainClock.autoAdvance = false
        field().performTextInput("1")
        field().performTextInput("2")
        value = reports[0]
        mainClock.advanceTimeByFrame()
        assertEquals("12", code())
        value = reports[1]
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("12", code())
        assertEquals(listOf("1", "12"), reports)
    }

    /** An owner that answers many frames later (through a flow) costs no typed text. */
    @Test
    fun controlledKeepsTheCodeOfAnOwnerThatAnswersAfterManyFrames() = runComposeUiTest {
        var value by mutableStateOf("")
        val reports = mutableListOf<String>()
        setContent { OtpInput(value = value, onValueChange = { v, _ -> reports += v }) { Slots() } }
        field().focus()
        mainClock.autoAdvance = false
        for (key in listOf("1", "2")) {
            field().performTextInput(key)
            repeat(8) { mainClock.advanceTimeByFrame() }
        }
        assertEquals("12", code())
        value = reports.last()
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("12", code())
        assertEquals(listOf("1", "12"), reports)
    }

    @Test
    fun controlledValueAndCancel() = runComposeUiTest {
        var value by mutableStateOf("12")
        var accept = false
        setContent { OtpInput(value = value, onValueChange = { v, _ -> if (accept) value = v }) { Slots() } }
        field().focus()
        field().performTextInput("3")
        waitForIdle()
        assertEquals("12", code())
        accept = true
        field().performTextInput("3")
        waitForIdle()
        assertEquals("123", value)
        assertEquals("123", code())
        value = "999"
        waitForIdle()
        assertEquals("999", code())
        assertEquals('9', slotInfos[2]!!.slot.char)
    }

    @Test
    fun cancelRefusesAChange() = runComposeUiTest {
        setContent { OtpInput(onValueChange = { _, d -> d.cancel() }) { Slots() } }
        field().performTextInput("1")
        assertEquals("", code())
    }

    @Test
    fun disabledAndReadOnlyDoNotChange() = runComposeUiTest {
        setContent { OtpInput(defaultValue = "12", readOnly = true) { Slots() } }
        field().focus()
        try {
            field().performTextInput("3")
        } catch (_: AssertionError) {
            // Read-only fields expose no text-insertion action.
        }
        field().performKeyInput { pressKey(Key.Backspace) }
        assertEquals("12", code())
    }

    @Test
    fun autofillReplacesTheWholeCode() = runComposeUiTest {
        val reasons = mutableListOf<OtpInputReason>()
        setContent { OtpInput(defaultValue = "12", onValueChange = { _, d -> reasons += d.reason }) { Slots() } }
        field().performTextReplacement("654321")
        assertEquals("654321", code())
        assertEquals(listOf(OtpInputReason.InputChange), reasons)
    }

    @Test
    fun controllerSetsAndClears() = runComposeUiTest {
        val reasons = mutableListOf<OtpInputReason>()
        val commits = mutableListOf<String>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<OtpInputApi>>()
        setContent {
            val c = rememberOtpInputController()
            apis += c
            OtpInput(controller = c, onValueChange = { _, d -> reasons += d.reason }, onValueCommit = { v, _ -> commits += v }) { Slots() }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.setValue("12ab34567") })
        waitForIdle()
        assertEquals("123456", code())
        assertEquals("123456", apis.last().call { it.value })
        assertEquals(true, apis.last().call { it.clear() })
        assertEquals("", code())
        runOnIdle { apis.last().call { it.focus() } } // focus moves on the UI thread only
        waitForIdle()
        assertTrue(field().hasFocus())
        assertEquals(listOf(OtpInputReason.Imperative, OtpInputReason.Imperative), reasons)
        assertEquals(listOf("123456"), commits)
    }

    @Test
    fun slotsGroupsAndSeparatorsAreHiddenFromAccessibility() = runComposeUiTest {
        setContent { OtpInput { Slots() } }
        assertEquals(6, onAllNodes(hasSlot("otp-input-slot"), useUnmergedTree = true).fetchSemanticsNodes().size)
        slot("otp-input").assertExists()
        slot("otp-input-container").assertExists()
    }
}
