package com.mikepenz.uisdk.components.accordion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.AccordionBaseApi
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AccordionPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Set<String>, AccordionReason>>()
    private var held: AccordionBaseApi<String>? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own(listOf("a")) }
        with(parts) {
            assertReplaceable("accordion", "accordion-item", "accordion-header", "accordion-trigger", "accordion-panel")
        }
    }

    @Test
    fun ownPartsOpenTheSameItems() = runComposeUiTest {
        parts.own = true
        setContent { Own(emptyList()) }
        val first = onAllNodes(hasSlot("accordion-trigger")).onFirst()
        first.performMouseInput { click() }
        slot("accordion-panel").assertExists()
        first.focus()
        press(Key.Enter)
        slot("accordion-panel").assertDoesNotExist()
        assertTrue(first.hasFocus())
        assertEquals(listOf(
            setOf("a") to AccordionReason.TriggerPress,
            emptySet<String>() to AccordionReason.TriggerPress,
        ), heard)
        runOnIdle { val _ = held?.open("b") }
        assertEquals(setOf("b") to AccordionReason.Imperative, heard.last())
    }

    @androidx.compose.runtime.Composable
    private fun Own(initial: List<String>) {
        MultiAccordion<String>(
            modifier = parts.modifier("accordion"),
            defaultValue = initial.toSet(),
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("accordion") { modifier, _, content -> Column(modifier) { content() } },
        ) {
            held = api
            for (value in listOf("a", "b")) {
                AccordionItem(
                    value,
                    parts.modifier("accordion-item"),
                    render = parts.render("accordion-item") { modifier, _, content -> Column(modifier) { content() } },
                ) {
                    AccordionHeader(parts.modifier("accordion-header"), render = parts.render("accordion-header")) {
                        AccordionTrigger(
                            parts.modifier("accordion-trigger").size(30.dp),
                            render = parts.render("accordion-trigger"),
                        ) { BasicText("$value ${api.isOpen(value)}") }
                    }
                    AccordionPanel(parts.modifier("accordion-panel"), render = parts.render("accordion-panel")) { BasicText("panel") }
                }
            }
        }
    }
}
