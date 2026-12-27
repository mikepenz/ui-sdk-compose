package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.mikepenz.uisdk.components.calendar.TestParts
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.calendar.day
import com.mikepenz.uisdk.components.datepicker.DateRangePicker
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Back behaves like Escape in the components that treat Escape specially. */
@OptIn(ExperimentalTestApi::class)
class BackTest {
    private val input = DirectNavigationEventInput()
    private val owner = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher()
    }

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        owner.navigationEventDispatcher.addInput(input)
        setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                PopupHost(Modifier.fillMaxSize()) { content() }
            }
        }
    }

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag, useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.back() {
        runOnIdle { input.backCompleted() }
        waitForIdle()
    }

    @Test
    fun aSelectInADialogClosesBeforeTheDialog() = runComposeUiTest {
        show {
            Dialog {
                DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DialogContent(Modifier.testTag("content")) {
                    Select(items = listOf(ListOption("apple", "Apple"))) {
                        SelectTrigger(Modifier.testTag("select").size(100.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                        SelectContent(Modifier.testTag("list")) {
                            SelectList { o -> SelectItem(o.value, Modifier.size(100.dp, 24.dp)) { SelectItemText() } }
                        }
                    }
                }
            }
        }
        click("trigger")
        click("select")
        assertTrue(exists("list"))
        back()
        assertFalse(exists("list"))
        assertTrue(exists("content"))
        back()
        assertFalse(exists("content"))
    }

    @Test
    fun backCancelsAnUnfinishedDateRangeFirst() = runComposeUiTest {
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        show {
            DateRangePicker(
                today = date(2026, 11, 7),
                onOpenChange = { o, d -> opens += o to d.reason },
            ) {
                DatePickerTrigger(Modifier.testTag("date")) { Box(Modifier.size(30.dp)) }
                DatePickerContent(Modifier.testTag("calendar")) { TestParts() }
            }
        }
        click("date")
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        back()
        assertTrue(exists("calendar"), "the first Back only drops the range start")
        back()
        assertFalse(exists("calendar"))
        assertEquals(false to DatePickerOpenReason.Back, opens.last())
    }
}
