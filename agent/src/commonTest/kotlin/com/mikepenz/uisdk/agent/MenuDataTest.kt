package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuData
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Menus described as data: searched and acted on while closed, without `agentPart(items = ...)`. */
class MenuDataTest {
    private val actions = mutableListOf<String>()
    private val checks = mutableListOf<Boolean>()
    private val asked = mutableListOf<String>()

    private val items = listOf(
        MenuData.Item("new", "New file"),
        MenuData.Item("wipe", "Wipe", agentHidden = true),
        MenuData.Item("delete", "Delete", agentConfirm = "deletes the file"),
        MenuData.Checkbox("wrap", "Word wrap"),
        MenuData.Group("Internal", listOf(MenuData.Item("debug", "Debug")), agentHidden = true),
        MenuData.Submenu("Share", listOf(MenuData.Item("mail", "Email"), MenuData.Item("key", "Token", agentHidden = true))),
        MenuData.Submenu("Publish", listOf(MenuData.Item("web", "Website")), agentConfirm = "goes public"),
    )

    @Composable
    private fun Files(modifier: Modifier = Modifier, onAction: suspend (String) -> Unit = {}) {
        Column(modifier) {
            Menu(
                items = items,
                onAction = { value, details ->
                    actions += "$value ${details.source}"
                    onAction(value)
                },
                onCheckedChange = { checked, _ -> checks += checked },
            ) {
                MenuTrigger(label = "File") { BasicText("File") }
                MenuContent()
            }
        }
    }

    private val policy = AgentPolicy(allow = {
        asked += it.confirm ?: "-"
        true
    })

    private fun searchAndAct(via: Via) = agentTest(via, content = { Files() }) {
        val found = query("""{"kind":"option"}""")
        listOf("File > New file", "File > Word wrap", "File > Share > Email", "File > Publish > Website").forEach {
            assertTrue(it in found, "$it missing in\n$found")
        }
        ok(click("File > Share > Email"))
        assertEquals(listOf("mail Agent"), actions)
        assertFalse("Email" in snapshot(), snapshot())
        ok(click("File > New file"))
        assertEquals(listOf("mail Agent", "new Agent"), actions)
    }

    @Test
    fun aClosedDataMenuIsSearchedAndActedOn() = searchAndAct(Via.Semantics)

    @Test
    fun aClosedDataMenuIsSearchedAndActedOnThroughTheRegistry() = searchAndAct(Via.Registry)

    @Test
    fun aClosedContextMenuGivenDataIsActedOn() = agentTest(
        Via.Semantics,
        content = {
            Menu(items = items, onAction = { value, _ -> actions += value }) {
                MenuContextTrigger(Modifier.agentLabel("Canvas")) { BasicText("Canvas") }
                MenuContent()
            }
        },
    ) {
        assertTrue("Canvas > Share > Email" in query("""{"kind":"option"}"""))
        ok(click("Canvas > Share > Email"))
        ok(click("Canvas > New file"))
        assertEquals(listOf("mail", "new"), actions)
    }

    @Test
    fun theClosedMenusOfAMenubarGivenDataAreActedOn() = agentTest(
        Via.Semantics,
        content = {
            Menubar {
                listOf("File", "Edit").forEach { name ->
                    val data = listOf(MenuData.Item("$name item", "$name item"))
                    Menu(items = data, onAction = { value, _ -> actions += value }) {
                        MenuTrigger(label = name) { BasicText(name) }
                        MenuContent()
                    }
                }
            }
        },
    ) {
        ok(click("Edit > Edit item"))
        ok(click("File > File item"))
        assertEquals(listOf("Edit item", "File item"), actions)
    }

    @Test
    fun hiddenEntriesAreNeverToldClosedOrOpen() = agentTest(Via.Semantics, content = { Files() }) {
        val hidden = listOf("Wipe", "Debug", "Internal", "Token")
        fun check(text: String) = hidden.forEach { assertFalse(it in text, "$it told in\n$text") }
        check(query("""{"kind":"option"}"""))
        check(snapshot())
        hidden.forEach { assertTrue(act(click("File > $it")).isError, it) }
        ok(step(ref("menu", "File"), "open"))
        check(snapshot())
        check(query("""{"kind":"option"}"""))
        ok(step("Share", "open"))
        check(snapshot())
        check(query("""{"kind":"option"}"""))
        assertEquals(emptyList(), actions)
    }

    @Test
    fun anEntrysConfirmIsAskedOnce() = agentTest(Via.Semantics, policy, { Files() }) {
        ok(click("File > Delete"))
        assertEquals(listOf("deletes the file"), asked)
        assertEquals(listOf("delete Agent"), actions)
    }

    @Test
    fun aSubmenusConfirmCoversItsEntries() = agentTest(Via.Semantics, policy, { Files() }) {
        ok(click("File > Publish > Website"))
        assertEquals(listOf("goes public"), asked)
        assertEquals(listOf("web Agent"), actions)
    }

    @Test
    fun aRefusedConfirmRunsNothing() = agentTest(Via.Semantics, AgentPolicy(allow = { false }), { Files() }) {
        assertTrue(act(click("File > Delete")).isError)
        assertTrue(act(click("File > Publish > Website")).isError)
        assertEquals(emptyList(), actions)
    }

    @Test
    fun marksAroundTheMenuCoverItsData() = agentTest(Via.Semantics, policy, { Files(Modifier.agentConfirm("admin only")) }) {
        ok(click("File > New file"))
        assertEquals(listOf("admin only"), asked)
        asked.clear()
        ok(click("File > Share > Email"))
        assertEquals(listOf("admin only"), asked)
        assertEquals(listOf("new Agent", "mail Agent"), actions)
    }

    @Test
    fun aHiddenMenuTellsNothing() = agentTest(Via.Semantics, content = { Files(Modifier.agentHidden()) }) {
        val found = query("""{"kind":"option"}""")
        assertFalse("New file" in found, found)
        assertTrue(act(click("File > New file")).isError)
        assertEquals(emptyList(), actions)
    }

    @Composable
    private fun Scoped(hidden: Boolean = false, confirm: String? = null) {
        AgentScope(hidden = hidden, confirm = confirm) { Files() }
    }

    private fun aScopeAroundAClosedDataMenuAsks(via: Via) = agentTest(via, policy, { Scoped(confirm = "admin only") }) {
        ok(click("File > New file"))
        ok(click("File > Share > Email"))
        assertEquals(listOf("admin only", "admin only"), asked)
    }

    @Test
    fun aScopeAroundAClosedDataMenuAsks() = aScopeAroundAClosedDataMenuAsks(Via.Semantics)

    @Test
    fun aScopeAroundAClosedDataMenuAsksThroughTheRegistry() = aScopeAroundAClosedDataMenuAsks(Via.Registry)

    private fun aHiddenScopeTellsNoEntry(via: Via) = agentTest(via, content = { Scoped(hidden = true) }) {
        val told = query("""{"kind":"option"}""") + snapshot()
        listOf("New file", "Email", "Website", "Share", "Publish").forEach { assertFalse(it in told, "$it told in\n$told") }
        assertTrue(act(click("File > New file")).isError)
        assertEquals(emptyList(), actions)
    }

    @Test
    fun aHiddenScopeTellsNoEntry() = aHiddenScopeTellsNoEntry(Via.Semantics)

    @Test
    fun aHiddenScopeTellsNoEntryThroughTheRegistry() = aHiddenScopeTellsNoEntry(Via.Registry)

    @Test
    fun aCheckedEntryIsPressedAgainToUncheckIt() = agentTest(Via.Semantics, content = { Files() }) {
        ok(click("File > Word wrap"))
        ok(click("File > Word wrap"))
        assertEquals(listOf(true, false), checks)
        // A checked entry is not the menu's value.
        ok(click("File > Word wrap"))
        assertFalse("=Word wrap" in snapshot(), snapshot())
    }

    @Test
    fun aPendingEntryStaysInItsOpenMenu(): TestResult {
        val gate = CompletableDeferred<Unit>()
        return agentTest(Via.Semantics, content = { Files(onAction = { gate.await() }) }) {
            ok(click("File > New file"))
            assertTrue("New file(disabled)" in snapshot() || "disabled" in snapshot(), snapshot())
            assertTrue(act(click("File > New file")).isError)
            assertEquals(1, actions.size)
            gate.complete(Unit)
            test.waitForIdle()
            assertFalse("New file" in snapshot(), snapshot())
        }
    }
}
