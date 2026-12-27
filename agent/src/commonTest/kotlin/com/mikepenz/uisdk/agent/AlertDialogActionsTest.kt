@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.overlay.ConfirmOptions
import com.mikepenz.uisdk.components.overlay.OverlayHost
import com.mikepenz.uisdk.components.overlay.Overlays
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TRIGGER = "Delete account"

/** `alert-dialog.setOpen`, through the bridge. */
abstract class AlertDialogActionsTest(private val via: Via) {
    private val calls: OpenCalls = mutableListOf()
    private val answers = mutableListOf<Boolean>()
    private val listed = AgentPolicy(actions = setOf("alert-dialog.setOpen"))

    @Composable
    private fun Buttons() {
        Box(Modifier.size(10.dp))
    }

    @Composable
    private fun Delete(dismissible: Boolean = true) {
        AlertDialog(
            onOpenChange = { next, details -> calls += Triple(next, details.reason, details.source) },
            dismissible = dismissible,
        ) {
            AlertDialogTrigger(Modifier.agentLabel(TRIGGER)) { BasicText(TRIGGER) }
            AlertDialogContent {
                Column {
                    AlertDialogTitle(text = "Delete it?") { BasicText("Delete it?") }
                    AlertDialogClose(Modifier.agentLabel("Keep")) { Buttons() }
                    AlertDialogClose(Modifier.agentLabel("Delete"), value = CONFIRM_VALUE) { Buttons() }
                }
            }
        }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Delete() }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(setOpen(TRIGGER, true), "has no action")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aDialogPermissionIsNotOne() = agentTest(via, AgentPolicy(actions = setOf("dialog.setOpen")), content = { Delete() }) {
        refusedStep(setOpen(TRIGGER, true), "has no action")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun theTriggerOpensAndTheContentDismisses() = agentTest(via, listed, content = { Delete() }) {
        ok(setOpen(TRIGGER, true))
        assertTrue("run=[setOpen(open)]" in line("\"Delete it?\""), snapshot())
        ok(setOpen("Delete it?", false))
        assertEquals<List<Any>>(listOf(opened(true), opened(false)), calls)
    }

    @Test
    fun anAlertDialogThatIsNotDismissibleStays() = agentTest(via, listed, content = { Delete(dismissible = false) }) {
        ok(setOpen(TRIGGER, true))
        refusedStep(setOpen("Delete it?", false), "that is not possible now")
        assertEquals<List<Any>>(listOf(opened(true)), calls)
    }

    @Test
    fun dismissingAQuestionNeverConfirmsIt() = agentTest(
        via,
        listed,
        content = {
            val asked = remember { Overlays() }
            LaunchedEffect(asked.hasHost) { if (asked.hasHost) answers += asked.confirm(ConfirmOptions("Delete it?")) }
            OverlayHost(asked) {
                AlertDialogContent {
                    Column {
                        AlertDialogTitle(text = "Delete it?") { BasicText("Delete it?") }
                        AlertDialogClose(Modifier.agentLabel("Delete"), value = CONFIRM_VALUE) { Buttons() }
                    }
                }
            }
        },
    ) {
        ok(setOpen("Delete it?", false))
        assertEquals(listOf(false), answers)
    }
}

class SemanticsAlertDialogActionsTest : AlertDialogActionsTest(Via.Semantics)

class RegistryAlertDialogActionsTest : AlertDialogActionsTest(Via.Registry)
