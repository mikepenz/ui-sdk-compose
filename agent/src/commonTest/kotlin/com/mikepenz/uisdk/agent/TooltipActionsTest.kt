@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `tooltip.setOpen`, through the bridge. */
abstract class TooltipActionsTest(private val via: Via) {
    private val calls: OpenCalls = mutableListOf()
    private var saved = 0
    private val listed = AgentPolicy(actions = setOf("tooltip.setOpen"))

    @Composable
    private fun Hint(disabled: Boolean = false) {
        Tooltip(
            onOpenChange = { next, details -> calls += Triple(next, details.reason, details.source) },
            disabled = disabled,
            text = "Saves the draft",
        ) {
            // Around a control, so the trigger's line has no name of its own to clash with the button's.
            TooltipTrigger(focusable = false) {
                Button(onClick = { saved++ }, Modifier.agentLabel("Save")) { BasicText("Save") }
            }
            TooltipContent(Modifier.agentLabel("Save hint")) { BasicText("Saves the draft", Modifier.size(80.dp, 20.dp)) }
        }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Hint() }) {
        assertFalse("run=" in snapshot(), snapshot())
    }

    @Test
    fun triggerAndContentBothOfferItWhileOpen() = agentTest(via, listed, content = { Hint() }) {
        val trigger = line("tooltip", "run=[setOpen(open)]").trim().substringBefore(' ')
        ok(setOpen(trigger, true))
        assertTrue("run=[setOpen(open)]" in line("tooltip \"Save hint\""), snapshot())
        assertTrue("run=[setOpen(open)]" in line("$trigger tooltip"), snapshot())
        ok(setOpen("Save hint", false))
        assertEquals<List<Any>>(listOf(opened(true), opened(false)), calls)
        ok(click("Save"))
        assertEquals(1, saved)
    }

    @Test
    fun aDisabledTooltipOpensNothing() = agentTest(via, listed, content = { Hint(disabled = true) }) {
        refusedStep(setOpen(line("tooltip", "run=").trim().substringBefore(' '), true), "is disabled")
        assertEquals(emptyList(), calls)
    }
}

class SemanticsTooltipActionsTest : TooltipActionsTest(Via.Semantics)

class RegistryTooltipActionsTest : TooltipActionsTest(Via.Registry)
