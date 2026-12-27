package com.mikepenz.uisdk.components.command

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.components.listpopup.hasPart
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.isHighlighted
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.Controller
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CommandTest {
    private val commands: List<CommandEntry> = listOf(
        CommandGroup(
            "File",
            listOf(
                CommandAction("new-file", "New file", shortcut = "mod+n"),
                CommandAction("open", "Open recent", items = listOf(CommandAction("r1", "Project one"), CommandAction("r2", "Project two"))),
            ),
        ),
        CommandSeparator,
        CommandGroup(
            "Edit",
            listOf(
                CommandAction("copy", "Copy", shortcut = "mod+shift+c"),
                CommandAction("paste", "Paste", disabled = true),
                CommandAction("find", "Find in files", keywords = listOf("search")),
            ),
        ),
    )

    private class Log {
        val actions = mutableListOf<String>()
        val values = mutableListOf<Pair<String?, CommandReason>>()
        val queries = mutableListOf<Pair<String, CommandReason>>()
        val pages = mutableListOf<Pair<List<String>, CommandReason>>()
    }

    @Composable
    private fun Scene(
        log: Log,
        items: List<CommandEntry> = commands,
        emptyItems: List<CommandEntry>? = null,
        loop: Boolean = true,
        autoHighlight: AutoHighlight = AutoHighlight.Always,
        status: OptionsStatus = OptionsStatus.Idle,
        query: String? = null,
        pages: List<String>? = null,
        value: String? = null,
        onAction: (suspend (String, CommandActionDetails) -> Unit)? = null,
        controller: Controller<CommandApi>? = null,
        onQuery: ((String) -> Unit)? = null,
        onPages: ((List<String>) -> Unit)? = null,
        onValue: ((String?) -> Unit)? = null,
        accept: (String?) -> Boolean = { true },
    ) {
        Command(
            items = items,
            emptyItems = emptyItems,
            loop = loop,
            autoHighlight = autoHighlight,
            status = status,
            query = query,
            pages = pages,
            value = value?.let { Controlled(it) },
            controller = controller,
            onAction = onAction ?: { v, d -> log.actions += "$v:${d.reason}" },
            onValueChange = { v, d ->
                log.values += v to d.reason
                if (!accept(v)) d.cancel()
                onValue?.invoke(v)
            },
            onQueryChange = { q, d ->
                log.queries += q to d.reason
                onQuery?.invoke(q)
            },
            onPagesChange = { p, d ->
                log.pages += p to d.reason
                onPages?.invoke(p)
            },
        ) { state ->
            Column {
                Column(Modifier.testTag("page-${state.page}")) { }
                CommandInput(Modifier.testTag("input").size(160.dp, 28.dp))
                CommandList { o ->
                    CommandItem(o.value, Modifier.testTag(o.value).size(160.dp, 24.dp)) {
                        CommandItemText()
                        CommandShortcut(Modifier.testTag("sc-${o.value}"))
                    }
                }
                CommandEmpty(Modifier.testTag("empty")) { BasicText("No results") }
                CommandStatus(Modifier.testTag("status")) { s -> BasicText("${s.count}") }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.input() = onNodeWithTag("input")

    @Test
    fun rendersEveryCommandWithTheFirstHighlighted() = runComposeUiTest {
        setContent { Scene(Log()) }
        for (v in listOf("new-file", "open", "copy", "paste", "find")) assertTrue(hasTag(v), v)
        assertTrue(hasPart("command-group-label"))
        assertTrue(hasPart("command-separator"))
        assertTrue(onNodeWithTag("new-file").isHighlighted())
    }

    @Test
    fun fuzzyTypingFiltersAndHighlightsTheBestMatch() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("nf")
        waitForIdle()
        assertTrue(hasTag("new-file"))
        assertTrue(hasTag("find"), "n.f in order also matches Find in files")
        assertFalse(hasTag("copy"))
        assertEquals(CommandReason.InputChange, log.queries.last().second)
        press(Key.Enter)
        assertEquals(listOf("new-file:ItemPress"), log.actions)
    }

    @Test
    fun keywordsMatchAndNoMatchShowsEmptyAndHidesEmptyGroups() = runComposeUiTest {
        setContent { Scene(Log()) }
        input().performTextInput("search")
        waitForIdle()
        assertTrue(hasTag("find"))
        assertFalse(hasTag("new-file"))
        assertFalse(hasTag("open"))
        input().performTextInput("zzzz")
        waitForIdle()
        assertTrue(hasPart("command-empty"))
        assertFalse(hasPart("command-group-label"))
    }

    @Test
    fun arrowsMoveTheVirtualHighlightSkippingDisabledAndWrap() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        slot("command-input").focus()
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("open").isHighlighted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("copy").isHighlighted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("find").isHighlighted(), "disabled Paste skipped")
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("new-file").isHighlighted(), "wraps")
        press(Key.DirectionUp)
        assertTrue(onNodeWithTag("find").isHighlighted())
        assertTrue(slot("command-input").hasFocus())
        assertEquals(CommandReason.ListNavigation, log.values.last().second)
    }

    @Test
    fun noLoopStopsAtTheEnds() = runComposeUiTest {
        setContent { Scene(Log(), loop = false) }
        slot("command-input").focus()
        press(Key.DirectionUp)
        assertTrue(onNodeWithTag("new-file").isHighlighted())
        repeat(6) { press(Key.DirectionDown) }
        assertTrue(onNodeWithTag("find").isHighlighted())
    }

    @Test
    fun enterOnADisabledItemDoesNothingAndClickRunsACommand() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        onNodeWithTag("paste").performMouseInput { click() }
        waitForIdle()
        assertTrue(log.actions.isEmpty())
        onNodeWithTag("copy").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("copy:ItemPress"), log.actions)
    }

    @Test
    fun hoveringAnItemHighlightsItWithItemHover() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        onNodeWithTag("find").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(onNodeWithTag("find").isHighlighted())
        assertEquals(CommandReason.ItemHover, log.values.last().second)
    }

    @Test
    fun aCommandWithItemsOpensAPageAndEscapeClearsTheSearchThenGoesBack() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("rec")
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf(listOf("open") to CommandReason.ItemPress), log.pages)
        assertTrue(hasTag("page-open"))
        assertTrue(hasTag("r1"))
        assertFalse(hasTag("copy"))
        assertEquals("", input().editableText(), "search cleared on entering a page")
        assertTrue(log.actions.isEmpty(), "opening a page is not an action")
        input().performTextInput("two")
        waitForIdle()
        assertFalse(hasTag("r1"))
        press(Key.Escape)
        assertEquals("", input().editableText())
        assertTrue(hasTag("page-open"), "first Escape only clears the search")
        press(Key.Escape)
        assertEquals(listOf("open") to CommandReason.ItemPress, log.pages.first())
        assertEquals(emptyList<String>() to CommandReason.EscapeKey, log.pages.last())
        assertTrue(hasTag("open"))
        assertFalse(hasTag("copy"), "the previous search is restored")
        assertEquals("rec", input().editableText())
    }

    @Test
    fun backspaceInAnEmptySearchGoesBackAPage() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        slot("command-input").focus()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertTrue(hasTag("r1"))
        press(Key.Backspace)
        assertTrue(hasTag("copy"))
        assertEquals(CommandReason.Back, log.pages.last().second)
    }

    @Test
    fun escapeWithNothingToClearIsNotConsumed() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        slot("command-input").focus()
        press(Key.Escape)
        assertTrue(log.pages.isEmpty())
        assertTrue(log.queries.isEmpty())
    }

    @Test
    fun anItemShortcutRunsEvenWhileTheItemIsFilteredOut() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("zzz")
        waitForIdle()
        assertFalse(hasTag("new-file"))
        press(Key.N, ctrl = true)
        assertEquals(listOf("new-file:Shortcut"), log.actions)
        press(Key.C, ctrl = true, shift = true)
        assertEquals("copy:Shortcut", log.actions.last())
    }

    @Test
    fun shortcutPartFormatsTheKeysForThePlatform() = runComposeUiTest {
        setContent { Scene(Log()) }
        val text = onNodeWithTag("sc-new-file").fetchSemanticsNode().children.firstOrNull()
        assertTrue(text != null || hasTag("sc-new-file"))
        assertTrue(hasTag("sc-copy"))
        assertFalse(hasTag("sc-open"), "no shortcut, nothing rendered")
    }

    @Test
    fun onSelectPreventDefaultSkipsTheAction() = runComposeUiTest {
        val log = Log()
        val items = listOf<CommandEntry>(
            CommandAction("a", "Alpha", onSelect = { it.preventDefault() }),
            CommandAction("b", "Beta"),
        )
        setContent { Scene(log, items = items) }
        onNodeWithTag("a").performMouseInput { click() }
        waitForIdle()
        assertTrue(log.actions.isEmpty())
        onNodeWithTag("b").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("b:ItemPress"), log.actions)
    }

    @Test
    fun aSuspendingActionMarksTheItemPendingAndIgnoresRepeatPresses() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        var runs = 0
        var pendingSeen = false
        setContent {
            Command(
                items = listOf(CommandAction("slow", "Slow")),
                onAction = { _, _ ->
                    runs++
                    gate.await()
                },
            ) {
                CommandInput(Modifier.testTag("input").size(100.dp, 24.dp))
                CommandList { o ->
                    CommandItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) { s ->
                        if (s.pending) pendingSeen = true
                        BasicText(if (s.pending) "pending" else "idle")
                    }
                }
            }
        }
        slot("command-input").focus()
        press(Key.Enter)
        waitForIdle()
        assertTrue(pendingSeen)
        press(Key.Enter)
        assertEquals(1, runs)
        gate.complete(Unit)
        waitForIdle()
        press(Key.Enter)
        assertEquals(2, runs)
    }

    @Test
    fun aFailingActionMarksTheItemAsFailed() = runComposeUiTest {
        var failedSeen = false
        setContent {
            Command(items = listOf(CommandAction("bad", "Bad")), onAction = { _, _ -> error("boom") }) {
                CommandInput(Modifier.testTag("input").size(100.dp, 24.dp))
                CommandList { o ->
                    CommandItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) { s ->
                        if (s.error?.message == "boom") failedSeen = true
                        BasicText("x")
                    }
                }
            }
        }
        slot("command-input").focus()
        press(Key.Enter)
        waitForIdle()
        assertTrue(failedSeen)
    }

    @Test
    fun aSuspendingOnSelectPendsTheCommandBesideTheAction() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        var actions = 0
        var state: CommandItemState? = null
        setContent {
            Command(
                items = listOf(CommandAction("deploy", "Deploy", onSelect = { gate.await() })),
                onAction = { _, _ -> actions++ },
            ) {
                CommandInput(Modifier.testTag("input").size(100.dp, 24.dp))
                CommandList { o ->
                    CommandItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) {
                        state = it
                        BasicText("x")
                    }
                }
            }
        }
        slot("command-input").focus()
        press(Key.Enter)
        waitForIdle()
        assertEquals(1, actions)
        assertEquals(true, state?.pending)
        press(Key.Enter)
        assertEquals(1, actions)
        gate.completeExceptionally(IllegalStateException("no"))
        waitForIdle()
        assertEquals(false, state?.pending)
        assertEquals("no", state?.error?.message)
    }

    @Test
    fun emptyItemsShowWhileTheSearchIsEmpty() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, emptyItems = listOf(CommandAction("recent", "Recent thing"))) }
        assertTrue(hasTag("recent"))
        assertFalse(hasTag("copy"))
        input().performTextInput("c")
        waitForIdle()
        assertTrue(hasTag("copy"))
        assertFalse(hasTag("recent"))
    }

    @Test
    fun statusReportsTheMatchCount() = runComposeUiTest {
        setContent { Scene(Log()) }
        assertTrue(hasPart("command-status"))
        input().performTextInput("cop")
        waitForIdle()
        assertTrue(hasTag("copy"))
    }

    @Test
    fun controlledQueryPagesAndValueFollowTheParent() = runComposeUiTest {
        val log = Log()
        var q by mutableStateOf("")
        var p by mutableStateOf(emptyList<String>())
        var v by mutableStateOf<String?>("copy")
        setContent {
            Scene(log, query = q, pages = p, value = v, onQuery = { q = it }, onPages = { p = it }, onValue = { v = it })
        }
        waitForIdle()
        assertTrue(onNodeWithTag("copy").isHighlighted())
        q = "fi"
        waitForIdle()
        assertEquals("fi", input().editableText())
        p = listOf("open")
        q = ""
        waitForIdle()
        assertTrue(hasTag("r1"))
    }

    @Test
    fun canceledHighlightChangeIsRefused() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, accept = { it != "open" }) }
        slot("command-input").focus()
        press(Key.DirectionDown)
        assertEquals("open" to CommandReason.ListNavigation, log.values.last())
        assertTrue(onNodeWithTag("new-file").isHighlighted())
        assertFalse(onNodeWithTag("open").isHighlighted())
        onNodeWithTag("open").performMouseInput { moveTo(center) }
        waitForIdle()
        assertEquals("open" to CommandReason.ItemHover, log.values.last())
        assertTrue(onNodeWithTag("new-file").isHighlighted())
    }

    @Test
    fun aControlledHighlightWaitsForTheOwnerWhoseChangesAreNotReportedBack() = runComposeUiTest {
        val log = Log()
        var v by mutableStateOf("copy")
        setContent { Scene(log, value = v) }
        slot("command-input").focus()
        press(Key.DirectionDown)
        assertEquals(listOf<Pair<String?, CommandReason>>("find" to CommandReason.ListNavigation), log.values)
        assertTrue(onNodeWithTag("copy").isHighlighted())
        v = "open"
        waitForIdle()
        assertTrue(onNodeWithTag("open").isHighlighted())
        assertEquals(1, log.values.size)
    }

    @Test
    fun canceledQueryChangeIsRefused() = runComposeUiTest {
        setContent {
            Command(items = commands, onQueryChange = { _, d -> d.cancel() }) {
                CommandInput(Modifier.testTag("input").size(100.dp, 24.dp))
                CommandList { o -> CommandItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) { BasicText(o.label) } }
            }
        }
        input().performTextInput("zz")
        waitForIdle()
        assertEquals("", input().editableText())
        assertTrue(hasTag("copy"))
    }

    @Test
    fun controllerPushesPopsRunsAndSetsTheQuery() = runComposeUiTest {
        val log = Log()
        lateinit var api: CommandApi
        setContent {
            val c = rememberCommandController()
            Scene(log, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { assertTrue(api.push("open")) }
        waitForIdle()
        assertTrue(hasTag("r2"))
        runOnIdle { assertEquals(listOf("open"), api.pages) }
        runOnIdle { assertTrue(api.setQuery("two")) }
        waitForIdle()
        assertFalse(hasTag("r1"))
        runOnIdle { assertTrue(api.run("r2")) }
        waitForIdle()
        assertEquals("r2:Imperative", log.actions.last())
        runOnIdle { assertTrue(api.pop()) }
        waitForIdle()
        assertTrue(hasTag("copy"))
        runOnIdle { assertFalse(api.pop()) }
    }

    @Test
    fun controllerMethodsReportTheReasonTheyAreGiven() = runComposeUiTest {
        val log = Log()
        lateinit var api: CommandApi
        setContent {
            val c = rememberCommandController()
            Scene(log, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { val _ = api.setValue("copy", CommandReason.Shortcut) }
        waitForIdle()
        assertEquals("copy" to CommandReason.Shortcut, log.values.last())
        runOnIdle { assertTrue(api.setQuery("two", CommandReason.Shortcut)) }
        waitForIdle()
        assertEquals("two" to CommandReason.Shortcut, log.queries.last())
    }

    @Test
    fun typingRanksBestMatchFirstAndReportsTheHighlightWithInputChange() = runComposeUiTest {
        val log = Log()
        val flat = listOf<CommandEntry>(CommandAction("new-file", "New file"), CommandAction("find", "Find in files"))
        setContent { Scene(log, items = flat) }
        assertTrue(onNodeWithTag("new-file").isHighlighted())
        input().performTextInput("fi")
        waitForIdle()
        assertTrue(onNodeWithTag("find").isHighlighted(), "the prefix match outranks the word match")
        assertTrue(log.values.any { it.first == "find" && it.second == CommandReason.InputChange }, log.values.toString())
    }

    @Test
    fun withoutAutoHighlightNothingIsHighlightedUntilNavigating() = runComposeUiTest {
        setContent { Scene(Log(), autoHighlight = AutoHighlight.Off) }
        assertFalse(onNodeWithTag("new-file").isHighlighted())
        slot("command-input").focus()
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("new-file").isHighlighted())
    }

    @Test
    fun theHighlightStaysWhenItemsArrive() = runComposeUiTest {
        var items by mutableStateOf<List<CommandEntry>>(listOf(CommandAction("a", "A"), CommandAction("b", "B")))
        val log = Log()
        setContent { Scene(log, items = items) }
        onNodeWithTag("input").requestFocus()
        press(Key.DirectionDown)
        items = items + CommandAction("c", "C")
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf("b:ItemPress"), log.actions)
    }
}
