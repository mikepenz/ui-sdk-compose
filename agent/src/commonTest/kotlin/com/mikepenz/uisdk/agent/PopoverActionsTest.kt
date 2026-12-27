@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `popover.setOpen`, through the bridge. */
abstract class PopoverActionsTest(private val via: Via) {
    private val calls: OpenCalls = mutableListOf()
    private val payloads = mutableListOf<Any?>()
    private val listed = AgentPolicy(actions = setOf("popover.setOpen"))

    @Composable
    private fun Share(defaultOpen: Boolean = false, dismissible: Boolean = true) {
        Popover(
            defaultOpen = defaultOpen,
            onOpenChange = { next, details -> calls += Triple(next, details.reason, details.source) },
            onPayloadChange = { payload, _ -> payloads += payload },
            dismissible = dismissible,
        ) {
            Row {
                PopoverTrigger(Modifier.agentLabel("Share A"), id = "a", payload = "A") { BasicText("Share A") }
                PopoverTrigger(Modifier.agentLabel("Share B"), id = "b", payload = "B") { BasicText("Share B") }
            }
            PopoverContent {
                Column { PopoverTitle(text = "Sharing") { BasicText("Sharing") } }
            }
        }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Share(defaultOpen = true) }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(setOpen("Share A", false), "has no action")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun triggerAndContentBothOfferItWhileOpen() = agentTest(via, listed, content = { Share() }) {
        ok(setOpen("Share A", true))
        assertTrue("run=[setOpen(open)]" in line("button \"Share A\""), snapshot())
        assertTrue("run=[setOpen(open)]" in line("popover \"Sharing\""), snapshot())
        ok(setOpen("Share A", false))
        assertEquals<List<Any>>(listOf(opened(true), opened(false)), calls)
        ok(setOpen("Share A", true))
        ok(setOpen("Sharing", false))
        assertFalse("Sharing" in snapshot(), snapshot())
    }

    @Test
    fun anotherTriggerTakesItOverWithItsPayload() = agentTest(via, listed, content = { Share() }) {
        ok(setOpen("Share A", true))
        ok(setOpen("Share B", true))
        assertEquals(listOf<Any?>("A", "B"), payloads)
        assertEquals<List<Any>>(listOf(opened(true)), calls)
    }

    @Test
    fun aPopoverThatIsNotDismissibleStays() = agentTest(via, listed, content = { Share(defaultOpen = true, dismissible = false) }) {
        refusedStep(setOpen("Share A", false), "that is not possible now")
        refusedStep(setOpen("Sharing", false), "that is not possible now")
        assertEquals(emptyList<Triple<Boolean, PopupReason, Any>>(), calls)
    }
}

class SemanticsPopoverActionsTest : PopoverActionsTest(Via.Semantics)

class RegistryPopoverActionsTest : PopoverActionsTest(Via.Registry)
