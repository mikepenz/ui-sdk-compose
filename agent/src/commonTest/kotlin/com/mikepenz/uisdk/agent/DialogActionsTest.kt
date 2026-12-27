@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a popup's `onOpenChange` heard. */
internal typealias OpenCalls = MutableList<Triple<Boolean, PopupReason, ChangeSource>>

internal fun opened(open: Boolean): Triple<Boolean, PopupReason, ChangeSource> =
    Triple(open, PopupReason.Imperative, ChangeSource.Agent)

internal fun setOpen(on: String, open: Boolean): String = runStep(on, "setOpen", open.toString())

/** Fails unless [step] is refused with [why]. */
internal suspend fun AgentHarness.refusedStep(step: String, why: String) {
    val reply = act(step)
    assertTrue(reply.isError && why in reply.text, reply.text)
}

/** The one control line of the snapshot holding all of [needles]; what says what lies behind a modal is none. */
internal suspend fun AgentHarness.line(vararg needles: String): String {
    val snapshot = snapshot()
    return snapshot.lines().singleOrNull { line -> !line.startsWith("behind") && needles.all { it in line } } ?: error("${needles.toList()} in\n$snapshot")
}

private const val TRIGGER = "Open settings"

/** `dialog.setOpen`, through the bridge. */
abstract class DialogActionsTest(private val via: Via) {
    private val calls: OpenCalls = mutableListOf()
    private var open = false
    private val listed = AgentPolicy(actions = setOf("dialog.setOpen"))

    @Composable
    private fun Settings(
        trigger: Modifier = Modifier,
        defaultOpen: Boolean = false,
        disabled: Boolean = false,
        dismissible: Boolean = true,
        cancel: Boolean = false,
        controlled: Boolean = false,
        action: (suspend (ChangeSource) -> Unit)? = null,
    ) {
        var value by remember { mutableStateOf(defaultOpen) }
        Dialog(
            open = if (controlled) value else null,
            defaultOpen = defaultOpen,
            onOpenChange = { next, details ->
                calls += Triple(next, details.reason, details.source)
                if (cancel) {
                    details.cancel()
                } else {
                    value = next
                    open = next
                }
            },
            dismissible = dismissible,
        ) {
            DialogTrigger(trigger.agentLabel(TRIGGER), disabled = disabled) { BasicText(TRIGGER) }
            DialogContent {
                Column {
                    DialogTitle(text = "Settings") { BasicText("Settings") }
                    DialogClose(Modifier.agentLabel("Save"), onAction = action) { Box(Modifier.size(10.dp)) }
                }
            }
        }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Settings() }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(setOpen(TRIGGER, true), "has no action")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun theTriggerOpensAndTheContentClosesAsTheAgent(): TestResult {
        val asked = mutableListOf<AgentStep>()
        val policy = AgentPolicy(
            allow = {
                asked += it
                true
            },
            actions = listed.actions,
        )
        return agentTest(via, policy, content = { Settings() }) {
            assertTrue("run=[setOpen(open)]" in line(TRIGGER), snapshot())
            ok(setOpen(TRIGGER, true))
            assertTrue(open)
            // The content declares it too, and each is offered it.
            assertTrue("run=[setOpen(open)]" in line("dialog \"Settings\""), snapshot())
            ok(setOpen("Settings", false))
            assertFalse(open)
            assertEquals<List<Any>>(listOf(opened(true), opened(false)), calls)
            assertEquals(listOf("dialog", "dialog"), asked.map { it.component })
            assertEquals(listOf("setOpen", "setOpen"), asked.map { it.name })
        }
    }

    @Test
    fun anOpenDialogStaysOpenWithoutACallback() = agentTest(via, listed, content = { Settings(defaultOpen = true) }) {
        ok(setOpen("Settings", true))
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aDialogThatIsNotDismissibleStays() = agentTest(via, listed, content = { Settings(defaultOpen = true, dismissible = false) }) {
        refusedStep(setOpen("Settings", false), "that is not possible now")
        assertEquals(emptyList(), calls)
        assertTrue("dialog \"Settings\"" in snapshot(), snapshot())
    }

    @Test
    fun aDialogRunningACloseActionStays() = agentTest(
        via,
        listed,
        content = { Settings(defaultOpen = true, action = { awaitCancellation() }) },
    ) {
        val _ = act(click("Save"))
        refusedStep(setOpen("Settings", false), "that is not possible now")
        assertEquals(emptyList(), calls)
    }

    private fun canceled(controlled: Boolean) = agentTest(via, listed, content = { Settings(cancel = true, controlled = controlled) }) {
        refusedStep(setOpen(TRIGGER, true), "the change was refused")
        assertEquals<List<Any>>(listOf(opened(true)), calls)
    }

    @Test
    fun aCanceledOpenIsAFailedStep() = canceled(controlled = false)

    @Test
    fun aCanceledControlledOpenIsAFailedStep() = canceled(controlled = true)

    @Test
    fun aDisabledTriggerOpensNothing() = agentTest(via, listed, content = { Settings(disabled = true) }) {
        refusedStep(setOpen(TRIGGER, true), "is disabled")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aSuppressedHostOpensNothing() = agentTest(via, listed, content = { PopupHost(suppressed = true) { Settings() } }) {
        refusedStep(setOpen(TRIGGER, true), "is disabled")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aMarkedTriggerNeedsAPerson() = agentTest(via, listed, content = { Settings(Modifier.agentConfirm("costs money")) }) {
        refusedStep(setOpen(TRIGGER, true), "needs a person")
        assertEquals(emptyList(), calls)
    }
}

class SemanticsDialogActionsTest : DialogActionsTest(Via.Semantics)

class RegistryDialogActionsTest : DialogActionsTest(Via.Registry)

/** A popup part declares actions of its own; those the app declares on it count instead. */
abstract class OwnPopupActionsTest(private val via: Via) {
    private val board = Board()

    @Test
    fun actionsOfTheAppOnADialogsContentAreKept() = agentTest(
        via,
        AgentPolicy(actions = setOf("dialog.clear", "dialog.setOpen")),
        content = {
            Dialog(defaultOpen = true) {
                DialogContent(Modifier.agentLabel("Board").agentActions(listOf(board.action("clear")))) { BasicText("x") }
            }
        },
    ) {
        assertTrue("run=[clear]" in line("dialog \"Board\""), snapshot())
        ok(runStep("Board", "clear"))
        assertEquals(listOf("clear[]"), board.ran)
    }
}

class SemanticsOwnPopupActionsTest : OwnPopupActionsTest(Via.Semantics)

class RegistryOwnPopupActionsTest : OwnPopupActionsTest(Via.Registry)
