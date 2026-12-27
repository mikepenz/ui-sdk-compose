@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.command

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.components.listpopup.item
import com.mikepenz.uisdk.components.listpopup.spec
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CommandActionTest {
    private val ran = mutableListOf<Triple<String, CommandReason, ChangeSource>>()
    private val pages = mutableListOf<Triple<List<String>, CommandReason, ChangeSource>>()
    private val highlights = mutableListOf<Pair<String?, ChangeSource>>()
    private var cancel = false

    private val items = listOf(
        CommandAction("new", "New file"),
        CommandAction("delete", "Delete file", disabled = true),
        CommandGroup(
            "View",
            listOf(
                CommandAction(
                    "theme",
                    "Theme",
                    items = listOf(CommandAction("dark", "Dark"), CommandAction("accent", "Accent", items = listOf(CommandAction("red", "Red")))),
                ),
            ),
        ),
        CommandAction("admin", "Admin", items = listOf(CommandAction("wipe", "Wipe")), onSelect = { it.preventDefault() }),
    )

    private fun ComposeUiTest.show(input: Boolean = true) {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Command(
                    items = items,
                    onValueChange = { v, d -> highlights += v to d.source },
                    onPagesChange = { v, d ->
                        pages += Triple(v, d.reason, d.source)
                        if (cancel) d.cancel()
                    },
                    onAction = { v, d -> ran += Triple(v, d.reason, d.source) },
                ) {
                    if (input) CommandInput(Modifier.size(200.dp, 30.dp))
                    CommandList { o -> CommandItem(o.value) { BasicText(o.label) } }
                }
            }
        }
        waitForIdle()
        highlights.clear()
    }

    private fun ComposeUiTest.run(name: String, vararg args: String): String? = act("command", name, *args)

    private fun ComposeUiTest.query(): String = slot("command-input").prop(SemanticsProperties.EditableText)!!.text

    @Test
    fun theRootDeclaresItsRowOnce() = runComposeUiTest {
        show()
        val expected = listOf(
            spec("run", item()),
            spec("setValue", item()),
            spec("setQuery", AgentArg("query")),
            spec("setPages", AgentArg("page", rest = true)),
        )
        assertEquals(expected, actions("command").map { it.spec })
        assertEquals(mapOf("run" to 1, "setValue" to 1, "setQuery" to 1, "setPages" to 1), declarations())
    }

    @Test
    fun itRunsOnlyAnEnabledCommandOfTheCurrentPage() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.NO_OPTION, run("run", "dark"))
        assertEquals(AgentRefusal.NO_OPTION, run("run", "New file"))
        assertEquals(AgentRefusal.DISABLED_OPTION, run("run", "delete"))
        assertEquals(emptyList(), ran)
        assertNull(run("run", "new"))
        assertEquals(listOf(Triple("new", CommandReason.Imperative, ChangeSource.Agent)), ran)
    }

    @Test
    fun itHighlightsAndSearchesAsTheAgent() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.DISABLED_OPTION, run("setValue", "delete"))
        assertNull(run("setValue", "admin"))
        assertNull(run("setValue", "admin"))
        assertEquals(listOf<Pair<String?, ChangeSource>>("admin" to ChangeSource.Agent), highlights)
        assertNull(run("setQuery", "new"))
        waitForIdle()
        assertEquals("new", query())
        // What the search hides cannot be highlighted.
        assertEquals(AgentRefusal.UNAVAILABLE, run("setValue", "admin"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setQuery", "a\nb"))
    }

    @Test
    fun withoutASearchInputThereIsNoSearchText() = runComposeUiTest {
        show(input = false)
        assertEquals(AgentRefusal.UNAVAILABLE, run("setQuery", "new"))
    }

    @Test
    fun setPagesOnlyGoesBack() = runComposeUiTest {
        show()
        assertNull(run("setQuery", "the"))
        waitForIdle()
        // A page is opened by running its command.
        assertEquals(AgentRefusal.UNAVAILABLE, run("setPages", "theme"))
        assertEquals(AgentRefusal.UNAVAILABLE, run("setPages", "admin"))
        assertEquals(emptyList(), pages)
        assertNull(run("run", "theme"))
        waitForIdle()
        assertNull(run("run", "accent"))
        waitForIdle()
        assertEquals("", query())
        assertEquals(AgentRefusal.UNAVAILABLE, run("setPages", "accent"))
        assertEquals(AgentRefusal.UNAVAILABLE, run("setPages", "theme", "accent", "red"))
        pages.clear()
        assertNull(run("setPages", "theme"))
        waitForIdle()
        assertNull(run("setPages"))
        waitForIdle()
        // Back on the first page, with the search that was left there.
        assertEquals("the", query())
        assertEquals(
            listOf(listOf("theme"), emptyList()).map { Triple(it, CommandReason.Imperative, ChangeSource.Agent) },
            pages,
        )
    }

    @Test
    fun aCanceledPageChangeFails() = runComposeUiTest {
        show()
        assertNull(run("run", "theme"))
        waitForIdle()
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setPages"))
        waitForIdle()
        assertNull(run("run", "dark"))
    }
}
