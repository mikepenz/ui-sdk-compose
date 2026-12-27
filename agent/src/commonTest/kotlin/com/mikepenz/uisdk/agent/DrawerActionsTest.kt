@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.drawer.DrawerSnapReason
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TRIGGER = "Open map"
private val HALF = UiSize.Dp(100.dp)
private val FULL = UiSize.Fraction(0.5)

private fun snapTo(point: String): String = runStep("Places", "setSnapPoint", point)

/** `drawer.setOpen` and `drawer.setSnapPoint`, through the bridge. */
abstract class DrawerActionsTest(private val via: Via) {
    private val calls: OpenCalls = mutableListOf()
    private val points = mutableListOf<Triple<UiSize, DrawerSnapReason, ChangeSource>>()
    private val listed = AgentPolicy(actions = setOf("drawer.setOpen", "drawer.setSnapPoint"))

    @Composable
    private fun Places(
        defaultOpen: Boolean = false,
        dismissible: Boolean = true,
        cancel: Boolean = false,
        controlled: Boolean = false,
    ) {
        var point by remember { mutableStateOf<UiSize>(HALF) }
        Drawer(
            defaultOpen = defaultOpen,
            onOpenChange = { next, details -> calls += Triple(next, details.reason, details.source) },
            snapPoints = listOf(HALF, FULL),
            snapPoint = if (controlled) point else null,
            onSnapPointChange = { next, details ->
                points += Triple(next, details.reason, details.source)
                if (cancel) details.cancel() else point = next
            },
            dismissible = dismissible,
        ) {
            DrawerTrigger(Modifier.agentLabel(TRIGGER)) { BasicText(TRIGGER) }
            DrawerContent(Modifier.fillMaxWidth().height(400.dp)) {
                DrawerTitle(text = "Places") { BasicText("Places") }
            }
        }
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Places(defaultOpen = true) }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(snapTo("0.5"), "has no action")
        assertEquals(emptyList(), points)
    }

    @Test
    fun itOpensMovesAndClosesAsTheAgent() = agentTest(via, listed, content = { Places() }) {
        ok(setOpen(TRIGGER, true))
        assertTrue("run=[setOpen(open)|setSnapPoint(point)]" in line("drawer \"Places\""), snapshot())
        ok(snapTo("0.5"))
        ok(snapTo("100px"))
        assertEquals<List<Any>>(
            listOf(
                Triple(FULL, DrawerSnapReason.Imperative, ChangeSource.Agent),
                Triple(HALF, DrawerSnapReason.Imperative, ChangeSource.Agent),
            ),
            points,
        )
        ok(setOpen("Places", false))
        assertEquals<List<Any>>(listOf(opened(true), opened(false)), calls)
    }

    @Test
    fun onlyAPointOfTheDrawerIsTaken() = agentTest(via, listed, content = { Places(defaultOpen = true) }) {
        refusedStep(snapTo("0.9"), "it has no such option")
        refusedStep(snapTo("content"), "it has no such option")
        refusedStep(snapTo("top"), "is not a value it takes")
        assertEquals(emptyList<Triple<UiSize, DrawerSnapReason, ChangeSource>>(), points)
    }

    private fun canceled(controlled: Boolean) =
        agentTest(via, listed, content = { Places(defaultOpen = true, cancel = true, controlled = controlled) }) {
            refusedStep(snapTo("0.5"), "the change was refused")
            assertEquals(listOf(FULL), points.map { it.first })
        }

    @Test
    fun aCanceledSnapIsAFailedStep() = canceled(controlled = false)

    @Test
    fun aCanceledControlledSnapIsAFailedStep() = canceled(controlled = true)

    @Test
    fun aDrawerThatIsNotDismissibleStays() = agentTest(via, listed, content = { Places(defaultOpen = true, dismissible = false) }) {
        refusedStep(setOpen("Places", false), "that is not possible now")
        assertEquals(emptyList<Triple<Boolean, PopupReason, ChangeSource>>(), calls)
    }
}

class SemanticsDrawerActionsTest : DrawerActionsTest(Via.Semantics)

class RegistryDrawerActionsTest : DrawerActionsTest(Via.Registry)
