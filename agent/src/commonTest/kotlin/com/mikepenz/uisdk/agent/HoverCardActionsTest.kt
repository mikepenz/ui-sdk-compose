@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.hovercard.HoverCard
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `hover-card.setOpen`, through the bridge. */
abstract class HoverCardActionsTest(private val via: Via) {
    private val calls: OpenCalls = mutableListOf()
    private var followed = 0
    private val listed = AgentPolicy(actions = setOf("hover-card.setOpen"))

    @Composable
    private fun Profile(disabled: Boolean = false) {
        HoverCard(
            onOpenChange = { next, details -> calls += Triple(next, details.reason, details.source) },
            disabled = disabled,
        ) {
            HoverCardTrigger(Modifier.agentLabel("Ada"), onClick = { followed++ }) { BasicText("Ada") }
            HoverCardContent(Modifier.agentLabel("Profile")) { BasicText("Writes programs") }
        }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Profile() }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(setOpen("Ada", true), "has no action")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun openingShowsTheCardAndFollowsNoLink() = agentTest(via, listed, content = { Profile() }) {
        ok(setOpen("Ada", true))
        assertEquals(0, followed)
        assertTrue("run=[setOpen(open)]" in line("link \"Ada\""), snapshot())
        assertTrue("run=[setOpen(open)]" in line("\"Profile\""), snapshot())
        ok(setOpen("Profile", false))
        assertEquals<List<Any>>(listOf(opened(true), opened(false)), calls)
    }

    @Test
    fun aDisabledCardStaysAPlainLink() = agentTest(via, listed, content = { Profile(disabled = true) }) {
        refusedStep(setOpen("Ada", true), "is disabled")
        assertEquals(emptyList(), calls)
    }
}

class SemanticsHoverCardActionsTest : HoverCardActionsTest(Via.Semantics)

class RegistryHoverCardActionsTest : HoverCardActionsTest(Via.Registry)
