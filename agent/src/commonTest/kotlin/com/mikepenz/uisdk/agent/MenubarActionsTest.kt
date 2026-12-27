@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val BAR = "Main menu"

/** `menubar.close` and `menu.setOpen` of the menus in a bar, through the bridge. */
abstract class MenubarActionsTest(private val via: Via) {
    private val calls = mutableListOf<Pair<String, Triple<Boolean, PopupReason, ChangeSource>>>()
    private val listed = AgentPolicy(actions = setOf("menubar.close", "menu.setOpen"))

    @Composable
    private fun Bar(cancelClose: Boolean = false, dismissible: Boolean = true) {
        Menubar(Modifier.agentLabel(BAR)) {
            for (name in listOf("File", "Edit")) {
                Menu(
                    onOpenChange = { next, details ->
                        calls += name to Triple(next, details.reason, details.source)
                        if (cancelClose && !next) details.cancel()
                    },
                    dismissible = dismissible,
                ) {
                    MenuTrigger(Modifier.agentLabel(name), label = name) { BasicText(name) }
                    MenuContent {
                        MenuItem(value = "new", modifier = Modifier.agentLabel("$name item")) { BasicText("$name item") }
                    }
                }
            }
        }
    }

    private fun close(): String = runStep(BAR, "close")

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Bar() }) {
        assertFalse("run=" in snapshot(), snapshot())
    }

    @Test
    fun itClosesTheOpenMenuAsTheAgent() = agentTest(via, listed, content = { Bar() }) {
        ok(setOpen("File", true))
        ok(close())
        assertFalse("File item" in snapshot(), snapshot())
        assertEquals(listOf("File" to opened(true), "File" to opened(false)), calls)
        // Nothing open is nothing to do.
        ok(close())
        assertEquals(2, calls.size)
    }

    @Test
    fun openingOneMenuClosesTheOther() = agentTest(via, listed, content = { Bar() }) {
        ok(setOpen("File", true))
        ok(setOpen("Edit", true))
        val snapshot = snapshot()
        assertTrue("Edit item" in snapshot && "File item" !in snapshot, snapshot)
        assertEquals(
            listOf("File" to opened(true), "File" to Triple(false, PopupReason.SubmenuSwitch, ChangeSource.Agent), "Edit" to opened(true)),
            calls,
        )
    }

    @Test
    fun aCanceledCloseIsAFailedStep() = agentTest(via, listed, content = { Bar(cancelClose = true) }) {
        ok(setOpen("File", true))
        refusedStep(close(), "the change was refused")
        refusedStep(setOpen("Edit", true), "the change was refused")
    }

    @Test
    fun aMenuThatIsNotDismissibleStays() = agentTest(via, listed, content = { Bar(dismissible = false) }) {
        ok(setOpen("File", true))
        refusedStep(close(), "that is not possible now")
    }
}

class SemanticsMenubarActionsTest : MenubarActionsTest(Via.Semantics)

class RegistryMenubarActionsTest : MenubarActionsTest(Via.Registry)
