@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TRIGGER = "File"
private const val AREA = "Canvas"

/** `menu.setOpen`, through the bridge. */
abstract class MenuActionsTest(private val via: Via) {
    private val calls: OpenCalls = mutableListOf()
    private val listed = AgentPolicy(actions = setOf("menu.setOpen"))

    @Composable
    private fun File(disabled: Boolean = false, dismissible: Boolean = true, cancel: Boolean = false, context: Boolean = false) {
        Menu(
            onOpenChange = { next, details ->
                calls += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
            dismissible = dismissible,
        ) {
            if (context) {
                MenuContextTrigger(Modifier.agentLabel(AREA).size(200.dp), disabled = disabled) { BasicText(AREA) }
            } else {
                MenuTrigger(Modifier.agentLabel(TRIGGER), disabled = disabled) { BasicText(TRIGGER) }
            }
            MenuContent {
                MenuItem(value = "new", modifier = Modifier.agentLabel("New")) { BasicText("New") }
            }
        }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { File() }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(setOpen(TRIGGER, true), "has no action")
        assertEquals(emptyList(), calls)
    }

    private fun opensAndCloses(on: String, context: Boolean) = agentTest(via, listed, content = { File(context = context) }) {
        ok(setOpen(on, true))
        // Still offered with the content on screen: only the trigger declares it.
        assertTrue("run=[setOpen(open)]" in line("\"$on\""), snapshot())
        assertTrue("New" in snapshot(), snapshot())
        ok(setOpen(on, false))
        assertFalse("New" in snapshot(), snapshot())
        assertEquals<List<Any>>(listOf(opened(true), opened(false)), calls)
    }

    @Test
    fun theTriggerOpensAndClosesAsTheAgent() = opensAndCloses(TRIGGER, context = false)

    @Test
    fun theContextTriggerOpensAndClosesAsTheAgent() = opensAndCloses(AREA, context = true)

    @Test
    fun aMenuThatIsNotDismissibleStays() = agentTest(via, listed, content = { File(dismissible = false) }) {
        ok(setOpen(TRIGGER, true))
        refusedStep(setOpen(TRIGGER, false), "that is not possible now")
        assertEquals<List<Any>>(listOf(opened(true)), calls)
    }

    private fun refused(why: String, on: String = TRIGGER, content: @Composable () -> Unit, heard: Int) =
        agentTest(via, listed, content) {
            refusedStep(setOpen(on, true), why)
            assertEquals(heard, calls.size)
            assertTrue(calls.all { it.second == PopupReason.Imperative }, "$calls")
        }

    @Test
    fun aCanceledOpenIsAFailedStep() = refused("the change was refused", content = { File(cancel = true) }, heard = 1)

    @Test
    fun aDisabledTriggerOpensNothing() = refused("is disabled", content = { File(disabled = true) }, heard = 0)

    @Test
    fun aDisabledContextTriggerOpensNothing() =
        refused("is disabled", AREA, content = { File(disabled = true, context = true) }, heard = 0)
}

class SemanticsMenuActionsTest : MenuActionsTest(Via.Semantics)

class RegistryMenuActionsTest : MenuActionsTest(Via.Registry)
