@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.SwitchReason
import com.mikepenz.uisdk.components.switch.SwitchState
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val SET_CHECKED = setOf("switch.setChecked")

private fun on(on: Boolean): String = runStep("Wi-Fi", "setChecked", on.toString())

/** The named action of a shipped component, through the bridge. */
abstract class SwitchActionsTest(private val via: Via) {
    private val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()
    private var checked = false

    @Composable
    private fun WiFi(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        cancel: Boolean = false,
        controlled: Boolean = false,
        render: PartRender<SwitchState>? = null,
    ) {
        var value by remember { mutableStateOf(false) }
        Switch(
            modifier = modifier.agentLabel("Wi-Fi"),
            checked = if (controlled) value else null,
            onCheckedChange = { next, details ->
                calls += Triple(next, details.reason, details.source)
                if (cancel) {
                    details.cancel()
                } else {
                    value = next
                    checked = next
                }
            },
            disabled = disabled,
            readOnly = readOnly,
            render = render,
        ) { Box(Modifier.size(10.dp)) { BasicText("Wi-Fi") } }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { WiFi() }) {
        assertFalse("run=" in snapshot(), snapshot())
        val reply = act(on(true))
        assertTrue(reply.isError && "has no action" in reply.text, reply.text)
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aListedOneRunsAsTheAgent(): TestResult {
        val asked = mutableListOf<AgentStep>()
        val policy = AgentPolicy(
            allow = {
                asked += it
                true
            },
            actions = SET_CHECKED,
        )
        return agentTest(via, policy, content = { WiFi() }) {
            assertTrue("run=[setChecked(checked)]" in snapshot(), snapshot())
            ok(on(true))
            assertTrue(checked)
            assertEquals(listOf(Triple(true, SwitchReason.Imperative, ChangeSource.Agent)), calls)
            val step = asked.single()
            assertEquals("switch", step.component)
            assertEquals("setChecked", step.name)
            assertEquals(null, step.actionLabel)
            assertEquals(listOf("true"), step.values)
        }
    }

    private fun refused(why: String, content: @Composable () -> Unit) =
        agentTest(via, AgentPolicy(actions = SET_CHECKED), content) {
            val reply = act(on(true))
            assertTrue(reply.isError && why in reply.text, reply.text)
            assertFalse(checked)
        }

    @Test
    fun aReadOnlySwitchRefuses() = refused("it is read-only") { WiFi(readOnly = true) }

    @Test
    fun aDisabledSwitchRefuses() = refused("is disabled") { WiFi(disabled = true) }

    @Test
    fun aCanceledChangeIsAFailedStep() = refused("the change was refused") { WiFi(cancel = true) }

    @Test
    fun aCanceledControlledChangeIsAFailedStep() = refused("the change was refused") { WiFi(cancel = true, controlled = true) }

    @Test
    fun aMarkedSwitchNeedsAPerson() = refused("needs a person") { WiFi(Modifier.agentConfirm("costs money")) }

    @Test
    fun anOtherArgumentIsRefused() = agentTest(via, AgentPolicy(actions = SET_CHECKED), content = { WiFi() }) {
        val reply = act(runStep("Wi-Fi", "setChecked", "maybe"))
        assertTrue(reply.isError && "maybe" !in reply.text.substringBefore('\n'), reply.text)
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aSecretSwitchOffersNothing() = agentTest(
        via,
        AgentPolicy(actions = SET_CHECKED),
        content = { WiFi(Modifier.agentSecret()) },
    ) {
        assertFalse("run=" in snapshot(), snapshot())
        assertTrue(act(on(true)).isError)
        assertFalse(checked)
    }

    @Test
    fun anElementOfTheAppThatKeepsTheWiringKeepsTheAction() = agentTest(
        via,
        AgentPolicy(actions = SET_CHECKED),
        content = { WiFi(render = { wiring, _, content -> Box(wiring) { content() } }) },
    ) {
        ok(on(true))
        assertTrue(checked)
    }

    @Test
    fun aMarkStaysOnTheActionOfAnElementOfTheApp() = refused("needs a person") {
        WiFi(Modifier.agentConfirm("costs money"), render = { wiring, _, content -> Box(wiring) { content() } })
    }

    @Test
    fun anElementThatDropsTheWiringHasNoAction() = agentTest(
        via,
        AgentPolicy(actions = SET_CHECKED),
        content = { WiFi(render = { _, _, content -> Box { content() } }) },
    ) {
        assertFalse("run=" in snapshot(), snapshot())
    }
}

class SemanticsSwitchActionsTest : SwitchActionsTest(Via.Semantics)

class RegistrySwitchActionsTest : SwitchActionsTest(Via.Registry)
