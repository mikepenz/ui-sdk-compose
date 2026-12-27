package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.testing.checkPattern
import com.mikepenz.uisdk.testing.hasSlot
import com.mikepenz.uisdk.testing.onSlot
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** A consumer's four components of their own, each held to its definition by `checkPattern`. */
@OptIn(ExperimentalTestApi::class)
class CustomComponentsTest {
    @Composable
    private fun Stepper(
        value: Int,
        wrap: Boolean = false,
        disabled: Boolean = false,
        range: IntRange = 0..100,
        step: Int = 1,
    ) {
        ValueStepper(
            label = "Amount",
            decreaseLabel = "Less",
            increaseLabel = "More",
            defaultValue = value,
            range = range,
            step = step,
            wrap = wrap,
            disabled = disabled,
            valueText = { "$it pieces" },
            decreaseContent = { BasicText("-", Modifier.size(20.dp)) },
            increaseContent = { BasicText("+", Modifier.size(20.dp)) },
        ) { BasicText(it, Modifier.size(80.dp, 20.dp)) }
    }

    private fun SemanticsNodeInteraction.current(): Float =
        fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

    private fun stepper(value: Int, content: @Composable () -> Unit) = runComposeUiTest {
        // region link-stepper-check
        setContent { content() }
        checkPattern(onSlot("value-stepper"), ValueStepperParts.definition)
        // endregion link-stepper-check
        assertEquals(value.toFloat(), onSlot("value-stepper").current())
    }

    @Test
    fun theStepperKeepsItsContract() = stepper(5) { Stepper(5) }

    @Test
    fun theStepperAtItsLimitKeepsItsContract() = stepper(100) { Stepper(100) }

    @Test
    fun theDisabledStepperKeepsItsContract() = stepper(5) { Stepper(5, disabled = true) }

    @Test
    fun theStepperRightToLeftKeepsItsContract() = stepper(5) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Stepper(5) }
    }

    /** Half hours of a day: End is 23:30, not the bound of the range, and a step further is midnight again. */
    @Test
    fun theWrappingStepperKeepsItsContract() = stepper(1410) { Stepper(1410, wrap = true, range = 0..1439, step = 30) }

    @Test
    fun theWrappingStepperGoesAround() = runComposeUiTest {
        setContent { Stepper(1410, wrap = true, range = 0..1439, step = 30) }
        onSlot("value-stepper").requestFocus()
        onSlot("value-stepper").performKeyInput { pressKey(Key.DirectionUp) }
        assertEquals(0f, onSlot("value-stepper").current())
        onSlot("value-stepper").performKeyInput { pressKey(Key.DirectionDown) }
        assertEquals(1410f, onSlot("value-stepper").current())
        onSlot("value-stepper").assertIsFocused()
    }

    @Composable
    private fun Confirm(cancelLabel: String?, onDelete: () -> Unit = {}) {
        PopupHost {
            ConfirmDelete("Delete", "Delete the file?", cancelLabel, "Delete for good", onDelete) {
                BasicText(it, Modifier.size(80.dp, 20.dp))
            }
        }
    }

    @Test
    fun theConfirmDialogKeepsItsContract() = runComposeUiTest {
        var deleted = 0
        setContent { Confirm("Keep") { deleted++ } }
        checkPattern(onSlot("confirm-delete"), ConfirmDeleteParts.definition)
        // A click, Enter and Space on the confirm button, and the dialog closed again.
        assertEquals(3, deleted)
        onAllNodes(hasSlot("confirm-delete-confirm"), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun aButtonOfTheDialogWithoutANameIsReported() = runComposeUiTest {
        setContent { Confirm(cancelLabel = null) }
        val error = assertFailsWith<AssertionError> {
            checkPattern(onSlot("confirm-delete"), ConfirmDeleteParts.definition)
        }
        assertContains(error.message.orEmpty(), "confirm-delete/cancel: has no name")
    }

    @Test
    fun theTwoThumbSliderKeepsItsContract() = runComposeUiTest {
        setContent { TimeWindow("Opening hours", listOf("Opens", "Closes")) }
        checkPattern(onSlot("time-window"), TimeWindowParts.definition)
        val hours = onAllNodes(hasSlot("time-window-thumb"), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ProgressBarRangeInfo].current }
        assertEquals(listOf(8f, 18f), hours)
    }

    @Test
    fun theDisabledTwoThumbSliderKeepsItsContract() = runComposeUiTest {
        setContent { TimeWindow("Opening hours", listOf("Opens", "Closes"), disabled = true) }
        checkPattern(onSlot("time-window"), TimeWindowParts.definition)
    }

    private val february = YearMonth.of(2026, 2)

    @Test
    fun theCalendarKeepsItsContract() = runComposeUiTest {
        setContent { MonthGrid("Delivery date", february) }
        checkPattern(onSlot("month-grid"), MonthGridParts.definition)
    }

    @Test
    fun theCalendarTurnsTheMonthAtItsEdge() = runComposeUiTest {
        setContent { MonthGrid("Delivery date", february) }
        val days = onAllNodes(hasSlot("month-grid-day"), useUnmergedTree = true)
        days[10].requestFocus()
        // The first page up reaches the top of the month or leaves it; a later one has left February.
        repeat(2) {
            onNode(isFocused(), useUnmergedTree = true).performKeyInput { pressKey(Key.PageUp) }
            waitForIdle()
        }
        onNode(hasText("January 2026"), useUnmergedTree = true).assertExists()
    }
}
