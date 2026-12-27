package com.mikepenz.uisdk.components.triggermenu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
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
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.Controller
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TriggerMenuTest {
    private val people = listOf(
        TriggerItem("alice", "Alice"),
        TriggerItem("albert", "Albert", disabled = true),
        TriggerItem("alan", "Alan"),
        TriggerItem("bob", "Bob", keywords = listOf("robert")),
    )

    private class Log {
        val selects = mutableListOf<String>()
        val details = mutableListOf<TriggerSelectDetails>()
        val opens = mutableListOf<Pair<Boolean, TriggerMenuReason>>()
        val queries = mutableListOf<String>()
        var submits = 0
    }

    @Composable
    private fun Scene(
        log: Log,
        triggers: List<TriggerDefinition>,
        withEmpty: Boolean = false,
        status: OptionsStatus = OptionsStatus.Idle,
        autoHighlight: AutoHighlight = AutoHighlight.Off,
        controller: Controller<TriggerMenuApi>? = null,
        onSelect: ((String, TriggerSelectDetails) -> Unit)? = null,
        state: TextFieldState = rememberTextFieldState(),
        onState: (TriggerMenuState) -> Unit = {},
    ) {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.offset(400.dp, 300.dp).size(40.dp).testTag("outside"))
            TriggerMenu(
                triggers = triggers,
                textState = state,
                controller = controller,
                status = status,
                autoHighlight = autoHighlight,
                onSubmit = { log.submits++ },
                keepOpenWhenEmpty = withEmpty,
                onOpenChange = { o, d -> log.opens += o to d.reason },
                onQueryChange = { q, _ -> log.queries += q },
                onSelect = { v, d ->
                    log.selects += v
                    log.details += d
                    onSelect?.invoke(v, d)
                },
            ) { s ->
                SideEffect { onState(s) }
                TriggerMenuInput(Modifier.testTag("input").size(260.dp, 30.dp))
                TriggerMenuContent(Modifier.testTag("content")) {
                    TriggerMenuList { o ->
                        TriggerMenuItem(o.value, Modifier.testTag(o.value).size(120.dp, 24.dp)) { TriggerMenuItemText() }
                    }
                    if (withEmpty) TriggerMenuEmpty(Modifier.testTag("empty")) { BasicText("No match") }
                }
                TriggerMenuHint(Modifier.testTag("hint"))
            }
        }
    }

    private val mention = TriggerDefinition("@", items = people)

    private fun androidx.compose.ui.test.ComposeUiTest.input() = onNodeWithTag("input")

    @Test
    fun typingATriggerOpensTheMenuFilteredByTheQueryAndFocusStaysInTheEditor() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("hi @al")
        waitForIdle()
        assertTrue(hasTag("alice"))
        assertTrue(hasTag("alan"))
        assertFalse(hasTag("bob"))
        assertEquals("al", log.queries.last())
        assertTrue(slot("trigger-menu-input").hasFocus())
        assertEquals(true to TriggerMenuReason.InputChange, log.opens.single())
    }

    @Test
    fun noMatchWithoutTheTriggerAtAWordBoundary() = runComposeUiTest {
        setContent { Scene(Log(), listOf(mention)) }
        input().performTextInput("mail@al")
        waitForIdle()
        assertFalse(hasTag("alice"))
    }

    @Test
    fun keywordsMatchAndDisabledItemsAreListedButSkipped() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("@rob")
        waitForIdle()
        assertTrue(hasTag("bob"))
        input().performTextInput("") // no-op
        press(Key.Backspace)
        press(Key.Backspace)
        press(Key.Backspace)
        waitForIdle()
        assertTrue(hasTag("albert"), "disabled items stay in the list")
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("alice").isHighlighted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("alan").isHighlighted(), "keyboard skips the disabled Albert")
    }

    @Test
    fun enterChoosesTheHighlightedItemInsertsTheLabelAndClosesTheMenu() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("hi @al")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForIdle()
        assertEquals(listOf("alice"), log.selects)
        assertEquals("hi @Alice ", input().editableText())
        assertFalse(hasTag("alice"))
        assertTrue(log.opens.last().first.not())
        assertEquals(ChangeSourceCheck.keyboard, log.details.single().source.name)
    }

    @Test
    fun tabChoosesTheHighlightedItem() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("@b")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Tab)
        assertEquals(listOf("bob"), log.selects)
        assertEquals("@Bob ", input().editableText())
    }

    @Test
    fun enterWithNothingHighlightedDoesNotChoose() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("@al")
        waitForIdle()
        press(Key.Enter)
        assertTrue(log.selects.isEmpty())
    }

    @Test
    fun autoHighlightLetsEnterChooseTheFirstMatch() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention), autoHighlight = AutoHighlight.Always) }
        input().performTextInput("@al")
        waitForIdle()
        assertTrue(onNodeWithTag("alice").isHighlighted())
        press(Key.Enter)
        assertEquals(listOf("alice"), log.selects)
    }

    @Test
    fun clickingAnItemChoosesIt() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("@")
        waitForIdle()
        onNodeWithTag("bob").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("bob"), log.selects)
        assertEquals("@Bob ", input().editableText())
        assertTrue(slot("trigger-menu-input").hasFocus())
    }

    @Test
    fun escapeDismissesTheMatchTypingDoesNotReopenAndTheShortcutDoes() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("@al")
        waitForIdle()
        press(Key.Escape)
        waitForIdle()
        assertFalse(hasTag("alice"))
        assertEquals(TriggerMenuReason.EscapeKey, log.opens.last().second)
        input().performTextInput("i")
        waitForIdle()
        assertFalse(hasTag("alice"), "the dismissed match stays closed while typing")
        press(Key.Spacebar, ctrl = true)
        waitForIdle()
        assertTrue(hasTag("alice"))
        assertEquals(TriggerMenuReason.Shortcut, log.opens.last().second)
    }

    @Test
    fun movingTheCaretOutOfTheMatchClosesTheMenu() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("a @al")
        waitForIdle()
        assertTrue(hasTag("alice"))
        press(Key.MoveHome)
        waitForIdle()
        assertFalse(hasTag("alice"))
        assertEquals(TriggerMenuReason.CaretMove, log.opens.last().second)
    }

    @Test
    fun startBoundaryCommandsIgnoreALeadingSpace() = runComposeUiTest {
        val log = Log()
        val slash = TriggerDefinition("/", boundary = TriggerBoundary.Start, items = listOf(TriggerItem("help", "help")))
        setContent { Scene(log, listOf(slash)) }
        input().performTextInput(" /he")
        waitForIdle()
        assertFalse(hasTag("help"))
        press(Key.MoveHome)
        press(Key.Delete)
        press(Key.MoveEnd)
        input().performTextInput("l")
        waitForIdle()
        assertTrue(hasTag("help"))
    }

    @Test
    fun emptyPartKeepsTheMenuOpenWithoutMatchesOtherwiseItCloses() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention), withEmpty = true) }
        input().performTextInput("@zzz")
        waitForIdle()
        assertTrue(hasPart("trigger-menu-empty"))
        assertTrue(log.opens.last().first)
    }

    @Test
    fun withoutAnEmptyPartTheMenuClosesUntilSomethingMatches() = runComposeUiTest {
        setContent { Scene(Log(), listOf(mention)) }
        input().performTextInput("@zzz")
        waitForIdle()
        assertFalse(hasPart("trigger-menu-list"))
        press(Key.Backspace)
        press(Key.Backspace)
        press(Key.Backspace)
        waitForIdle()
        assertTrue(hasPart("trigger-menu-list"))
    }

    @Test
    fun maxVisibleCapsTheDataItems() = runComposeUiTest {
        val capped = TriggerDefinition("@", items = people, maxVisible = 2)
        setContent { Scene(Log(), listOf(capped)) }
        input().performTextInput("@")
        waitForIdle()
        assertTrue(hasTag("alice"))
        assertTrue(hasTag("albert"))
        assertFalse(hasTag("alan"))
    }

    @Test
    fun customInsertReplacesTheTriggerAndQuery() = runComposeUiTest {
        val log = Log()
        val custom = TriggerDefinition("@", items = people, insert = { item, _ -> "[user:${item.value}]" })
        setContent { Scene(log, listOf(custom)) }
        input().performTextInput("hi @al")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("hi [user:alice]", input().editableText())
    }

    @Test
    fun preventDefaultSkipsTheInsertion() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention), onSelect = { _, d -> d.preventDefault() }) }
        input().performTextInput("@al")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("@al", input().editableText())
        assertEquals(listOf("alice"), log.selects)
    }

    @Test
    fun afterContinueKeepsTheMenuOpenForAnotherItem() = runComposeUiTest {
        val log = Log()
        val multi = TriggerDefinition("@", items = listOf(TriggerItem("alice", "Alice", after = TriggerAfter.Continue), TriggerItem("bob", "Bob")))
        setContent { Scene(log, listOf(multi)) }
        input().performTextInput("@")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForIdle()
        assertEquals("@Alice @", input().editableText())
        assertTrue(hasTag("bob"))
    }

    @Test
    fun afterSubmitAsksTheEditorToSend() = runComposeUiTest {
        val log = Log()
        val send = TriggerDefinition("/", boundary = TriggerBoundary.Start, items = listOf(TriggerItem("go", "go", after = TriggerAfter.Submit)))
        setContent { Scene(log, listOf(send)) }
        input().performTextInput("/")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(1, log.submits)
    }

    @Test
    fun tabNeverSubmits() = runComposeUiTest {
        val log = Log()
        val send = TriggerDefinition(
            "/",
            boundary = TriggerBoundary.Start,
            items = listOf(
                TriggerItem("go", "go", after = TriggerAfter.Submit),
                TriggerItem("say", "say", after = TriggerAfter.Submit, arguments = listOf(TriggerArgument("text"))),
            ),
        )
        setContent { Scene(log, listOf(send), autoHighlight = AutoHighlight.Always) }
        input().performTextInput("/")
        waitForIdle()
        press(Key.Tab)
        assertEquals(listOf("go"), log.selects)
        assertEquals("/go ", input().editableText())
        assertEquals(0, log.submits)

        input().performTextClearance()
        input().performTextInput("/say")
        waitForIdle()
        press(Key.Tab)
        input().performTextInput("hi")
        waitForIdle()
        press(Key.Tab)
        assertEquals(listOf("go", "say"), log.selects)
        assertEquals(0, log.submits)
    }

    @Test
    fun argumentsAreAskedInOrderTabAcceptsAndEnterFinishesWithOptionalOnesLeft() = runComposeUiTest {
        val log = Log()
        val ban = TriggerItem(
            "ban",
            "ban",
            arguments = listOf(
                TriggerArgument("user", items = listOf("alice", "bob")),
                TriggerArgument("reason", required = false),
            ),
        )
        val slash = TriggerDefinition("/", boundary = TriggerBoundary.Start, items = listOf(ban))
        var last: TriggerMenuState? = null
        setContent { Scene(log, listOf(slash), onState = { last = it }) }
        input().performTextInput("/b")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForIdle()
        assertEquals("/ban ", input().editableText())
        assertTrue(log.selects.isEmpty(), "not selected until the arguments are done")
        assertEquals("user", last?.argument)
        assertTrue(hasTag("alice"), "argument suggestions show")
        assertTrue(hasPart("trigger-menu-hint"))
        press(Key.DirectionDown)
        press(Key.Tab)
        waitForIdle()
        assertEquals("/ban alice ", input().editableText())
        assertEquals("reason", last?.argument)
        press(Key.Enter)
        waitForIdle()
        assertEquals(listOf("ban"), log.selects)
        assertEquals(mapOf("user" to "alice"), log.details.single().arguments)
    }

    @Test
    fun typedFreeTextAcceptsAnArgumentAndRequiredEmptyArgumentCannotFinish() = runComposeUiTest {
        val log = Log()
        val note = TriggerItem("note", "note", arguments = listOf(TriggerArgument("text")))
        val slash = TriggerDefinition("/", boundary = TriggerBoundary.Start, items = listOf(note))
        setContent { Scene(log, listOf(slash)) }
        input().performTextInput("/n")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForIdle()
        press(Key.Enter)
        assertTrue(log.selects.isEmpty(), "a required argument cannot be skipped")
        input().performTextInput("remember")
        press(Key.Enter)
        waitForIdle()
        assertEquals(mapOf("text" to "remember"), log.details.single().arguments)
    }

    @Test
    fun backspaceAtTheStartOfAnArgumentGoesBackToThePreviousOne() = runComposeUiTest {
        val log = Log()
        val two = TriggerItem("mv", "mv", arguments = listOf(TriggerArgument("from"), TriggerArgument("to")))
        val slash = TriggerDefinition("/", boundary = TriggerBoundary.Start, items = listOf(two))
        var last: TriggerMenuState? = null
        setContent { Scene(log, listOf(slash), onState = { last = it }) }
        input().performTextInput("/m")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        input().performTextInput("a")
        press(Key.Tab)
        waitForIdle()
        assertEquals("to", last?.argument)
        press(Key.Backspace)
        waitForIdle()
        assertEquals("from", last?.argument)
        assertEquals("/mv ", input().editableText())
    }

    @Test
    fun loaderItemsAreShownWhileStatusIsLoadingAndNotFiltered() = runComposeUiTest {
        val log = Log()
        val remote = TriggerDefinition(
            "@",
            loader = { q ->
                delay(50)
                listOf(TriggerItem("r-$q", "Remote $q"))
            },
        )
        setContent { Scene(log, listOf(remote), withEmpty = true) }
        input().performTextInput("@zz")
        waitForIdle()
        mainClock.advanceTimeBy(200)
        waitForIdle()
        assertTrue(hasTag("r-zz"), "loaded items are not narrowed by the typed text")
    }

    @Test
    fun controllerMethodsReportTheReasonTheyAreGiven() = runComposeUiTest {
        val log = Log()
        lateinit var api: TriggerMenuApi
        setContent {
            val c = rememberTriggerMenuController()
            Scene(log, listOf(mention), controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        slot("trigger-menu-input").focus()
        runOnIdle { assertTrue(api.open()) }
        waitForIdle()
        runOnIdle { assertTrue(api.close()) }
        waitForIdle()
        assertEquals(false to TriggerMenuReason.Imperative, log.opens.last())
        runOnIdle { assertTrue(api.setOpen(true, TriggerMenuReason.Shortcut)) }
        waitForIdle()
        assertEquals(true to TriggerMenuReason.Shortcut, log.opens.last())
    }

    @Test
    fun controllerOpensInsertsAndChooses() = runComposeUiTest {
        val log = Log()
        lateinit var api: TriggerMenuApi
        setContent {
            val c = rememberTriggerMenuController()
            Scene(log, listOf(mention), controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        slot("trigger-menu-input").focus()
        runOnIdle { assertTrue(api.open()) }
        waitForIdle()
        assertEquals("@", input().editableText())
        assertTrue(hasTag("alice"))
        runOnIdle { assertTrue(api.isOpen) }
        runOnIdle { assertEquals("", api.query) }
        runOnIdle { assertTrue(api.close()) }
        waitForIdle()
        assertFalse(hasTag("alice"))
        runOnIdle { assertTrue(api.setOpen(true)) }
        waitForIdle()
        runOnIdle { assertTrue(api.choose("bob")) }
        waitForIdle()
        assertEquals("@Bob ", input().editableText())
        assertEquals(listOf("bob"), log.selects)
        runOnIdle { assertFalse(api.choose("bob")) }
        runOnIdle { assertNull(api.match) }
    }

    @Test
    fun outsideClickDismissesTheMatch() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, listOf(mention)) }
        input().performTextInput("@a")
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("alice"))
        assertEquals(TriggerMenuReason.OutsidePress, log.opens.last().second)
    }

    @Test
    fun itemsOfAGroupAreListedTogetherUnderItsLabel() = runComposeUiTest {
        val commands = TriggerDefinition(
            "/",
            items = listOf(
                TriggerItem("bold", group = "Format"),
                TriggerItem("image", group = "Insert"),
                TriggerItem("italic", group = "Format"),
            ),
        )
        setContent { Scene(Log(), listOf(commands)) }
        input().performTextInput("/")
        waitForIdle()
        onNodeWithText("Format").assertExists()
        onNodeWithText("Insert").assertExists()
        val top = listOf("bold", "italic", "image").map { onNodeWithTag(it).getBoundsInRoot().top }
        assertEquals(top.sorted(), top)
        input().performTextInput("im")
        waitForIdle()
        onNodeWithText("Format").assertDoesNotExist()
    }

    @Test
    fun theFirstMatchIsHighlightedByDefault() = runComposeUiTest {
        val state = TextFieldState()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                TriggerMenu(triggers = listOf(mention), textState = state) {
                    TriggerMenuInput(Modifier.testTag("input").size(260.dp, 30.dp))
                    TriggerMenuContent { TriggerMenuList { o -> TriggerMenuItem(o.value, Modifier.testTag(o.value).size(120.dp, 24.dp)) { } } }
                }
            }
        }
        input().performTextInput("@al")
        waitForIdle()
        assertTrue(onNodeWithTag("alice").isHighlighted())
    }

    @Test
    fun aPrefilledMatchOpensOnlyOnceTheUserTypes() = runComposeUiTest {
        setContent { Scene(Log(), listOf(mention), state = rememberTextFieldState("hi @al")) }
        input().performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("alice"), "focus does not open")
        input().performTextInputSelection(TextRange(6))
        waitForIdle()
        assertFalse(hasTag("alice"), "a caret move does not open")
        input().performTextInput("i")
        waitForIdle()
        assertTrue(hasTag("alice"))
    }

    @Test
    fun movingTheCaretBackIntoAMatchDoesNotReopenIt() = runComposeUiTest {
        setContent { Scene(Log(), listOf(mention)) }
        input().performTextInput("@al x")
        input().performTextClearance()
        input().performTextInput("@al")
        waitForIdle()
        assertTrue(hasTag("alice"))
        input().performTextInput(" x")
        waitForIdle()
        assertFalse(hasTag("alice"))
        input().performTextInputSelection(TextRange(3))
        waitForIdle()
        assertFalse(hasTag("alice"))
    }

    @Test
    fun keysAreLeftToTheInputMethodWhileItComposes() = runComposeUiTest {
        val log = Log()
        var composing = false
        setContent {
            val state = rememberTextFieldState()
            val field = rememberTextFieldAdapter(state)
            val adapter = remember(field) {
                object : TextEditorAdapter by field {
                    override fun composing(): Boolean = composing
                }
            }
            PopupHost(Modifier.fillMaxSize()) {
                TriggerMenu(triggers = listOf(mention), textState = state, editor = adapter, onSelect = { v, _ -> log.selects += v }) {
                    TriggerMenuInput(Modifier.testTag("input").size(260.dp, 30.dp))
                    TriggerMenuContent {
                        TriggerMenuList { o -> TriggerMenuItem(o.value, Modifier.testTag(o.value).size(120.dp, 24.dp)) { TriggerMenuItemText() } }
                    }
                }
            }
        }
        input().performTextInput("@al")
        waitForIdle()
        press(Key.DirectionDown)
        composing = true
        press(Key.Enter)
        press(Key.Escape)
        waitForIdle()
        assertTrue(log.selects.isEmpty())
        assertTrue(hasTag("alice"))
        composing = false
        input().focus()
        press(Key.Escape)
        waitForIdle()
        assertFalse(hasTag("alice"))
    }
}

private object ChangeSourceCheck {
    const val keyboard = "Keyboard"
}
