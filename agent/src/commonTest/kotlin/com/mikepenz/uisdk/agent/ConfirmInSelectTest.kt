package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.select.MultiSelect
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectReason
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val REASON = "Changes the bill"

private val PLANS = listOf(
    ListOption("free", "Free"),
    ListOption("team", "Team yearly"),
    ListOption("enterprise", "Enterprise", agentConfirm = "Signs a contract"),
    ListOption("trial", "Trial"),
)

private class Plan {
    var chosen by mutableStateOf(setOf("free"))
}

/** Where the confirm mark is declared. */
private enum class Mark { Container, Trigger, Scope }

@Composable
private fun PlanSelect(s: Plan, mark: Mark, multiple: Boolean) {
    val select: @Composable () -> Unit = {
        val change: (Set<String>, ChangeDetails<SelectReason>) -> Unit = { next, _ -> s.chosen = next }
        if (multiple) {
            MultiSelect(
                items = PLANS,
                value = s.chosen,
                onValueChange = change,
            ) {
                SelectTrigger(Modifier.agentLabel("Plan").then(if (mark == Mark.Trigger) Modifier.agentConfirm(REASON) else Modifier)) {
                    SelectValue(placeholder = "Choose")
                }
                SelectContent {
                    SelectList { option ->
                        // One option words its own reason, in its data.
                        SelectItem(option.value) { SelectItemText() }
                    }
                }
            }
        } else {
            Select(
                items = PLANS,
                value = Controlled(s.chosen.firstOrNull()),
                onValueChange = { key, details -> change(setOfNotNull(key), details) },
            ) {
                SelectTrigger(Modifier.agentLabel("Plan").then(if (mark == Mark.Trigger) Modifier.agentConfirm(REASON) else Modifier)) {
                    SelectValue(placeholder = "Choose")
                }
                SelectContent {
                    SelectList { option ->
                        // One option words its own reason, in its data.
                        SelectItem(option.value) { SelectItemText() }
                    }
                }
            }
        }
    }
    when (mark) {
        Mark.Container -> Column(Modifier.agentConfirm(REASON)) { select() }
        Mark.Trigger -> select()
        Mark.Scope -> AgentScope(confirm = REASON) { select() }
    }
}

/** One `set` under a confirm mark is one question, and only about what it says it sets. */
abstract class ConfirmInSelectTest(private val via: Via) {
    private suspend fun AgentScenes.plan(
        mark: Mark,
        multiple: Boolean = false,
        policy: AgentPolicy,
        block: suspend AgentHarness.(Plan) -> Unit,
    ) {
        val s = Plan()
        scene(via, policy, { PlanSelect(s, mark, multiple) }) { block(s) }
    }

    private fun asking(asked: MutableList<AgentStep>, allow: (AgentStep) -> Boolean = { true }): AgentPolicy =
        AgentPolicy(allow = { asked += it; allow(it) })

    @Test
    fun settingAMarkedSelectAsksOnce() = agentScenes {
        for (mark in Mark.entries) {
            val asked = mutableListOf<AgentStep>()
            plan(mark, policy = asking(asked)) { s ->
                ok(set("Plan", str("Team yearly")))
                assertEquals(setOf("team"), s.chosen, "$mark")
                assertEquals(listOf("set" to REASON), asked.map { it.action to it.confirm }, "$mark")
                assertEquals(listOf("Team yearly"), asked.single().values, "$mark")
                // The next step is asked about again.
                ok(set("Plan", str("trial")))
                assertEquals(2, asked.size, "$mark")
            }
        }
    }

    @Test
    fun refusingItChoosesNothing() = agentScenes {
        for (mark in Mark.entries) {
            val asked = mutableListOf<AgentStep>()
            plan(mark, policy = asking(asked) { false }) { s ->
                val reply = act(set("Plan", str("Trial")))
                assertTrue(reply.isError && "not approved" in reply.text, "$mark ${reply.text}")
                assertEquals(setOf("free"), s.chosen, "$mark")
                assertEquals(1, asked.size, "$mark")
            }
        }
    }

    @Test
    fun anOptionWithAReasonOfItsOwnIsStillAskedAbout() = agentScenes {
        for (mark in Mark.entries) {
            val asked = mutableListOf<AgentStep>()
            plan(mark, policy = asking(asked) { it.confirm == REASON }) { s ->
                val reply = act(set("Plan", str("Enterprise")))
                assertTrue(reply.isError && "Signs a contract" in reply.text, "$mark ${reply.text}")
                assertEquals(setOf("free"), s.chosen, "$mark")
                assertEquals(listOf<String?>(REASON, "Signs a contract"), asked.map { it.confirm }, "$mark")
            }
        }
    }

    @Test
    fun anOptionTheStepOnlyHintedAtIsAskedAboutByName() = agentScenes {
        val asked = mutableListOf<AgentStep>()
        plan(Mark.Container, policy = asking(asked) { it.label != "Team yearly" }) { s ->
            val reply = act(set("Plan", str("yearly")))
            assertTrue(reply.isError && "not approved" in reply.text, reply.text)
            assertEquals(setOf("free"), s.chosen)
            assertEquals(listOf<String?>("Plan", "Team yearly"), asked.map { it.label })
        }
    }

    @Test
    fun settingAMarkedMultipleSelectAsksOnceForAllOfIt() = agentScenes {
        for (mark in Mark.entries) {
            val asked = mutableListOf<AgentStep>()
            plan(mark, multiple = true, policy = asking(asked)) { s ->
                ok(set("Plan", "[\"Trial\",\"Team yearly\"]"))
                assertEquals(setOf("trial", "team"), s.chosen.toSet(), "$mark")
                assertEquals(1, asked.size, "$mark ${asked.map { it.label }}")
                ok(set("Plan", "[]"))
                assertEquals(emptySet(), s.chosen, "$mark")
                assertEquals(2, asked.size, "$mark ${asked.map { it.label }}")
            }
        }
    }

    @Test
    fun settingAMarkedMenuAsksOnce(): TestResult {
        val asked = mutableListOf<AgentStep>()
        var ran = 0
        return agentTest(via, asking(asked), {
            Column(Modifier.agentConfirm(REASON)) {
                Menu(onAction = { _, _ -> ran++ }) {
                    MenuTrigger(Modifier.agentLabel("Actions")) { BasicText("Actions") }
                    MenuContent {
                        Column { MenuItem("wipe", label = "Wipe") { BasicText("Wipe") } }
                    }
                }
            }
        }) {
            ok(set("Actions", str("Wipe")))
            assertEquals(1, ran)
            assertEquals(listOf("set" to REASON), asked.map { it.action to it.confirm })
        }
    }

    @Test
    fun withoutAPolicyItNeedsAPerson() = agentScenes {
        for (mark in Mark.entries) {
            plan(mark, policy = AgentPolicy()) { s ->
                val reply = act(set("Plan", str("Trial")))
                assertTrue(reply.isError && "needs a person" in reply.text, "$mark ${reply.text}")
                assertEquals(setOf("free"), s.chosen, "$mark")
            }
        }
    }
}

class SemanticsConfirmInSelectTest : ConfirmInSelectTest(Via.Semantics)

class RegistryConfirmInSelectTest : ConfirmInSelectTest(Via.Registry)
