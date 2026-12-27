@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.autofill.FillableData
import androidx.compose.ui.autofill.createFromText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.TEST_TODAY
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.core.date.HourCycle
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals

class SoftKeyboardTest {
    private fun ComposeUiTest.date(ime: Boolean, onValue: (IsoDate?) -> Unit = {}) = setContent { Date(ime, onValue) }

    @Composable
    private fun Date(ime: Boolean, onValue: (IsoDate?) -> Unit) {
        DateInput(today = TEST_TODAY, ime = ime, onValueChange = { v, _ -> onValue(v) }) { info ->
            Row {
                info.segments.indices.forEach { DateInputSegment(it, Modifier.testTag("seg-$it")) { Box(Modifier.size(24.dp, 20.dp)) } }
            }
        }
    }

    // One keyboard field types every segment.
    private fun ComposeUiTest.field(): SemanticsNodeInteraction = slot("date-input-ime")

    @Test
    fun committedDigitsFillAndAdvanceAndSoftBackspaceDeletes() = runComposeUiTest {
        var value: IsoDate? = null
        date(ime = true) { value = it }
        onNodeWithTag("seg-0").performClick()
        waitForIdle()
        field().assertIsFocused()
        assertEquals(true, onNodeWithTag("seg-0").hasFocus())
        field().performTextInput("1")
        waitForIdle()
        field().performTextInput("0")
        waitForIdle()
        assertEquals(true, onNodeWithTag("seg-2").hasFocus())
        // Keys that arrive together count one by one.
        field().performTextInput("152026")
        waitForIdle()
        assertEquals(IsoDate(2026, 10, 15), value)
        // Removing the sentinel is how a soft keyboard reports Backspace.
        field().performTextReplacement("")
        waitForIdle()
        assertEquals(null, value)
    }

    // A new input session takes the keyboard a moment, and what is tapped meanwhile is lost.
    @Test
    fun fillingSegmentsKeepsOneInputSession() = runComposeUiTest {
        var sessions = 0
        var value: IsoDate? = null
        setContent {
            InterceptPlatformTextInput({ request, next ->
                sessions++
                next.startInputMethod(request)
            }) { Date(ime = true) { value = it } }
        }
        onNodeWithTag("seg-0").performClick()
        "10152026".forEach {
            waitForIdle()
            onNode(isFocused() and hasSetTextAction()).performTextInput(it.toString())
        }
        waitForIdle()
        assertEquals(IsoDate(2026, 10, 15), value)
        assertEquals(1, sessions)
    }

    @Test
    fun aHardwareKeyStillCountsOnce() = runComposeUiTest {
        date(ime = true)
        onNodeWithTag("seg-0").focus()
        waitForIdle()
        field().performKeyInput { pressKey(Key.One) }
        waitForIdle()
        field().performKeyInput { pressKey(Key.Two) }
        waitForIdle()
        assertEquals(true, onNodeWithTag("seg-2").hasFocus())
    }

    @Test
    fun tabStillWalksTheSegmentsAndLeavingStartsOver() = runComposeUiTest {
        setContent {
            Column {
                Date(ime = true) {}
                Box(Modifier.size(20.dp).testTag("next").focusable())
            }
        }
        onNodeWithTag("seg-0").focus()
        waitForIdle()
        listOf("seg-2", "seg-4").forEach {
            field().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            assertEquals(true, onNodeWithTag(it).hasFocus())
        }
        field().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onNodeWithTag("next").assertIsFocused()
        assertEquals(false, onNodeWithTag("seg-4").hasFocus())
    }

    @Test
    fun aFocusedSegmentSaysSoInItsState() = runComposeUiTest {
        var focused = emptyList<Boolean>()
        setContent {
            DateInput(today = TEST_TODAY, ime = true) { info ->
                Row {
                    info.segments.indices.forEach { i ->
                        DateInputSegment(i, Modifier.testTag("seg-$i")) {
                            if (i == 2) focused = listOf(it.focused, it.interaction.focused)
                            Box(Modifier.size(24.dp, 20.dp))
                        }
                    }
                }
            }
        }
        onNodeWithTag("seg-2").performClick()
        waitForIdle()
        assertEquals(listOf(true, true), focused)
        onNodeWithTag("seg-0").performClick()
        waitForIdle()
        assertEquals(listOf(false, false), focused)
    }

    @Test
    fun disablingAFocusedFieldLeavesNoSegmentFocused() = runComposeUiTest {
        var disabled by mutableStateOf(false)
        setContent {
            DateInput(today = TEST_TODAY, ime = true, disabled = disabled) { info ->
                Row { info.segments.indices.forEach { DateInputSegment(it, Modifier.testTag("seg-$it")) { Box(Modifier.size(24.dp, 20.dp)) } } }
            }
        }
        onNodeWithTag("seg-0").performClick()
        waitForIdle()
        disabled = true
        waitForIdle()
        assertEquals(false, onNodeWithTag("seg-0").hasFocus())
    }

    @Test
    fun theDefaultFollowsThePlatform() = runComposeUiTest {
        setContent {
            DateInput(today = TEST_TODAY) { info -> Row { info.segments.indices.forEach { DateInputSegment(it) {} } } }
        }
        assertEquals(if (platformSoftKeyboard) 1 else 0, onAllNodes(hasSlot("date-input-ime")).fetchSemanticsNodes().size)
    }

    @Test
    fun lettersPickTheDayPeriod() = runComposeUiTest {
        var value: String? = null
        setContent {
            TimeInput(ime = true, hourCycle = HourCycle.H12, defaultValue = "09:30", onValueChange = { v, _ -> value = v }) { info ->
                Row { info.segments.indices.forEach { TimeInputSegment(it) { Box(Modifier.size(24.dp, 20.dp)) } } }
            }
        }
        // Hour, ":", minute, " ", AM/PM.
        onAllNodes(hasSlot("time-input-segment"))[4].performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        slot("time-input-ime").performTextInput("p")
        waitForIdle()
        assertEquals("21:30", value)
    }

    @Test
    fun theTokenEditorReportsTheKeyboardFocusAsItsOwn() = runComposeUiTest {
        setContent { TokenInput(ime = true) { TokenInputEditor(Modifier.size(200.dp, 40.dp), renderText = {}, renderToken = {}) } }
        slot("token-input-editor").focus()
        waitForIdle()
        slot("token-input-ime").assertIsFocused()
        slot("token-input-editor").assertIsFocused()
    }

    @Test
    fun otpAsksForAOneTimeCodeAndTakesAnAutofilledOne() = runComposeUiTest {
        var value = ""
        setContent { OtpInput(onValueChange = { v, _ -> value = v }) { } }
        assertEquals(ContentType.SmsOtpCode, slot("otp-input").prop(SemanticsProperties.ContentType))
        // Desktop has no autofill, so no data to fill with: the rest runs on the other targets.
        val code = FillableData.createFromText("123-456") ?: return@runComposeUiTest
        slot("otp-input").performSemanticsAction(SemanticsActions.OnFillData) { val _ = it(code) }
        waitForIdle()
        assertEquals("123456", value)
    }
}
