package com.mikepenz.uisdk.components.accordion

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.AccordionReason
import com.mikepenz.uisdk.components.accordion.AccordionScope
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class AccordionActionTest {
    private var open = emptyList<String>()
    private val changes = mutableListOf<Pair<List<String>, Pair<AccordionReason, ChangeSource>>>()
    private val items = mutableListOf<Triple<String, Boolean, ChangeSource>>()

    /** `b` is disabled, `c` has a disabled trigger and `d` none. */
    @Composable
    private fun Demo(
        multiple: Boolean = false,
        collapsible: Boolean = true,
        disabled: Boolean = false,
        controlled: Boolean = false,
        cancel: Boolean = false,
        cancelItem: String? = null,
        start: List<String> = emptyList(),
    ) {
        var value by remember { mutableStateOf(start) }
        val change: (List<String>, ChangeDetails<AccordionReason>) -> Unit = { next, details ->
            changes += next to (details.reason to details.source)
            if (cancel) {
                details.cancel()
            } else {
                open = next
                value = next
            }
        }
        val items: @Composable AccordionScope<String>.() -> Unit = {
            listOf("a", "b", "c", "d", "e").forEach { v ->
                AccordionItem(
                    v,
                    disabled = v == "b",
                    onOpenChange = { next, details ->
                        items += Triple(v, next, details.source)
                        if (v == cancelItem) details.cancel()
                    },
                ) {
                    if (v != "d") AccordionTrigger(Modifier.size(40.dp, 20.dp), disabled = v == "c") { BasicText("t$v") }
                    AccordionPanel { BasicText("p$v") }
                }
            }
        }
        if (multiple) {
            MultiAccordion(
                value = if (controlled) value.toSet() else null,
                defaultValue = start.toSet(),
                onValueChange = { next, details -> change(next.toList(), details) },
                disabled = disabled,
            ) { items() }
        } else {
            Accordion(
                value = if (controlled) Controlled(value.firstOrNull()) else null,
                defaultValue = start.firstOrNull(),
                onValueChange = { next, details -> change(listOfNotNull(next), details) },
                collapsible = collapsible,
                disabled = disabled,
            ) { items() }
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(
            listOf("setValue(item*...)", "open(item*...)", "close(item*...)", "toggle(item*...)", "openAll()", "closeAll()"),
            actionRow("accordion"),
        )
    }

    @Test
    fun oneOpenItemReportsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("accordion", "open", "a"))
        assertEquals(listOf("a"), open)
        assertNull(runAction("accordion", "toggle", "e"))
        assertEquals(listOf("e"), open)
        assertNull(runAction("accordion", "setValue", "a"))
        assertNull(runAction("accordion", "close", "a"))
        assertEquals(emptyList(), open)
        assertEquals(List(4) { AccordionReason.Imperative to ChangeSource.Agent }, changes.map { it.second })
        // The sibling that closes hears it too.
        assertEquals(List(6) { ChangeSource.Agent }, items.map { it.third })
        assertEquals(listOf("a" to true, "a" to false, "e" to true, "a" to true, "e" to false, "a" to false), items.map { it.first to it.second })
    }

    @Test
    fun itDoesNoMoreThanTheTriggers() = runComposeUiTest {
        setContent { Demo() }
        assertEquals("an option it names is disabled", runAction("accordion", "open", "b"))
        assertEquals("an option it names is disabled", runAction("accordion", "open", "c"))
        assertEquals("an option it names is disabled", runAction("accordion", "open", "d"))
        assertEquals("it has no such option", runAction("accordion", "open", "z"))
        assertEquals("it takes one option", runAction("accordion", "open", "a", "e"))
        assertEquals("it takes one option", runAction("accordion", "setValue", "a", "e"))
        assertEquals("that is not possible now", runAction("accordion", "openAll"))
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), items)
    }

    @Test
    fun theOpenItemOfAnAccordionThatDoesNotCollapseStays() = runComposeUiTest {
        setContent { Demo(collapsible = false, start = listOf("a")) }
        assertEquals("that is not possible now", runAction("accordion", "close", "a"))
        assertEquals("that is not possible now", runAction("accordion", "toggle", "a"))
        assertEquals("that is not possible now", runAction("accordion", "setValue"))
        assertEquals("that is not possible now", runAction("accordion", "closeAll"))
        assertEquals(emptyList(), changes)
        assertNull(runAction("accordion", "setValue", "e"))
        assertEquals(listOf("e"), open)
    }

    @Test
    fun severalOpenItemsLeaveTheDisabledOnesAsTheyAre() = runComposeUiTest {
        setContent { Demo(multiple = true, start = listOf("b")) }
        assertNull(runAction("accordion", "openAll"))
        assertEquals(listOf("a", "b", "e"), open)
        assertNull(runAction("accordion", "setValue", "e"))
        assertEquals(listOf("b", "e"), open)
        assertNull(runAction("accordion", "closeAll"))
        assertEquals(listOf("b"), open)
        assertEquals(listOf("a" to true, "e" to true, "a" to false, "e" to false), items.map { it.first to it.second })
    }

    @Test
    fun aDisabledAccordionRefusesEveryAction() = runComposeUiTest {
        setContent { Demo(multiple = true, disabled = true) }
        listOf("setValue", "open", "close", "toggle", "openAll", "closeAll").forEach {
            assertEquals("it is disabled", runAction("accordion", it), it)
        }
        assertEquals(emptyList(), changes)
    }

    @Test
    fun aCancelRefusesTheAction() = runComposeUiTest {
        setContent { Demo(cancel = true) }
        assertEquals("the change was refused", runAction("accordion", "open", "a"))
        assertEquals(1, changes.size)
    }

    @Test
    fun aControlledCancelRefusesTheAction() = runComposeUiTest {
        setContent { Demo(cancel = true, controlled = true) }
        assertEquals("the change was refused", runAction("accordion", "open", "a"))
    }

    @Test
    fun anItemThatCancelsRefusesTheWholeAction() = runComposeUiTest {
        setContent { Demo(multiple = true, cancelItem = "e") }
        assertEquals("the change was refused", runAction("accordion", "openAll"))
        assertEquals(emptyList(), changes, "nothing is applied")
    }
}
