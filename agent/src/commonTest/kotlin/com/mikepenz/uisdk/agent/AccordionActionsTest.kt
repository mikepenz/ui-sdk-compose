@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("accordion.open", "accordion.openAll")

abstract class AccordionActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<List<String>, ChangeSource>>()

    @Composable
    private fun Faq(confirm: Boolean = false, hidden: Boolean = false) {
        MultiAccordion<String>(
            modifier = Modifier.agentLabel("Questions"),
            onValueChange = { next, details -> changes += next.toList() to details.source },
        ) {
            listOf("shipping", "returns").forEach { v ->
                AccordionItem(v) {
                    val mark = when {
                        v != "returns" -> Modifier
                        confirm -> Modifier.agentConfirm("costs money")
                        hidden -> Modifier.agentHidden()
                        else -> Modifier
                    }
                    AccordionTrigger(mark.size(100.dp, 20.dp).named(via, "About $v")) { BasicText("About $v") }
                    AccordionPanel { Column { BasicText("Text of $v") } }
                }
            }
        }
    }

    @Test
    fun listedActionsRunByTheKeyTheTriggerShows() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Faq() }) {
        val screen = snapshot()
        assertTrue("run=[open(item...)|openAll]" in screen, screen)
        assertTrue("=shipping" in screen, screen)
        ok(runStep("Questions", "open", "shipping"))
        ok(runStep("Questions", "openAll"))
        assertEquals(listOf(listOf("shipping") to ChangeSource.Agent, listOf("shipping", "returns") to ChangeSource.Agent), changes)
    }

    @Test
    fun anItemIsAlsoNamedByTheLabelOfItsTrigger() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Faq() }) {
        ok(runStep("Questions", "open", "About returns"))
        assertEquals(listOf(listOf("returns") to ChangeSource.Agent), changes)
    }

    @Test
    fun aHiddenTriggerCannotBeOpenedByLabelOrValue() =
        agentTest(via, AgentPolicy(actions = ACTIONS), content = { Faq(hidden = true) }) {
            refusedStep(runStep("Questions", "open", "returns"), "names no option")
            refusedStep(runStep("Questions", "open", "About returns"), "names no option")
            refusedStep(runStep("Questions", "open", "shipping", "returns"), "names no option")
            assertEquals(emptyList(), changes)
            ok(runStep("Questions", "open", "shipping"))
            assertEquals(listOf(listOf("shipping") to ChangeSource.Agent), changes)
        }

    /** The inner accordion offers nothing of its own here, so its triggers are options of neither. */
    @Test
    fun aTriggerOfAnAccordionInsideIsNoOptionOfTheOuterOne() =
        agentTest(via, AgentPolicy(actions = ACTIONS), content = { Nested() }) {
            refusedStep(runStep("Questions", "open", "Inner"), "names no option")
            refusedStep(runStep("Questions", "open", "shipping"), "names no option")
            assertEquals(emptyList(), changes)
        }

    @Composable
    private fun Nested() {
        Accordion<String>(
            modifier = Modifier.agentLabel("Questions"),
            defaultValue = "outer",
            onValueChange = { next, details -> changes += listOfNotNull(next) to details.source },
        ) {
            AccordionItem("shipping") {
                AccordionTrigger(Modifier.agentHidden().size(100.dp, 20.dp)) { BasicText("About shipping") }
            }
            AccordionItem("outer") {
                AccordionTrigger(Modifier.size(100.dp, 20.dp).named(via, "Outer")) { BasicText("Outer") }
                AccordionPanel {
                    Accordion<String>(modifier = Modifier.agentLabel("More").agentActions(emptyList())) {
                        AccordionItem("shipping") {
                            AccordionTrigger(Modifier.size(100.dp, 20.dp).named(via, "Inner")) { BasicText("Inner") }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aMarkedTriggerNeedsAPerson() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Faq(confirm = true) }) {
        val reply = act(runStep("Questions", "openAll"))
        assertTrue(reply.isError && "needs a person" in reply.text, reply.text)
        assertEquals(emptyList(), changes)
    }
}

class SemanticsAccordionActionsTest : AccordionActionsTest(Via.Semantics)

class RegistryAccordionActionsTest : AccordionActionsTest(Via.Registry)
