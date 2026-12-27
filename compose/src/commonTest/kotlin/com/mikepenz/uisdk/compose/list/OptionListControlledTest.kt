package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.list.ListFocus
import com.mikepenz.uisdk.core.list.ListHighlightReason
import com.mikepenz.uisdk.core.list.listOptionsOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** `rememberOptionList(highlighted, onHighlightedChange)` driven by keys and the pointer. */
@OptIn(ExperimentalTestApi::class)
class OptionListControlledTest {
    private var owned by mutableStateOf<String?>(null)
    private var accept = true
    private var cancel = false
    private val log = mutableListOf<String>()
    private val events = mutableListOf<Any?>()
    private lateinit var controller: OptionListHandle<String>
    private var items by mutableStateOf(listOptionsOf("a", "b", "c"))
    private var query by mutableStateOf("")
    private var controlled by mutableStateOf<Boolean?>(null)
    private var selects by mutableStateOf(false)
    private var round by mutableStateOf(0)

    private val record: (String?, ChangeDetails<ListHighlightReason>) -> Unit = { key, details ->
        log += "$key:${details.reasonId}"
        events += details.event
        if (cancel) details.cancel() else if (accept) owned = key
    }

    private fun ComposeUiTest.list(focus: ListFocus = ListFocus.Real, initial: String? = "a", fallback: String? = null) {
        owned = initial
        setContent {
            // A new round starts over with a list that remembers nothing.
            key(round) {
                val selection = rememberSelection(listOf("a", "b", "c"))
                controller = rememberOptionList(
                    items,
                    query = query,
                    focus = focus,
                    selection = selection.takeIf { selects },
                    initialHighlighted = fallback,
                    highlighted = if (controlled ?: (owned != null)) Controlled(owned) else null,
                    onHighlightedChange = record,
                )
                Column {
                    Box(Modifier.testTag("input").size(80.dp, 20.dp).optionListKeyboard(controller).focusable())
                    Column(Modifier.optionList(controller)) {
                        controller.options().forEach {
                            Box(Modifier.testTag(it.value).size(80.dp, 20.dp).optionListItem(controller, it.value))
                        }
                    }
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.key(tag: String, key: Key) {
        onNodeWithTag(tag).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.highlighted(tag: String) {
        onNodeWithTag(tag).assert(SemanticsMatcher.expectValue(OptionListSemantics.Highlighted, true))
        assertEquals(tag, controller.highlighted)
    }

    @Test
    fun keysAskTheOwnerWithTheReasonAndTheEvent() = runComposeUiTest {
        list(ListFocus.Virtual)
        onNodeWithTag("input").requestFocus()
        key("input", Key.DirectionDown)
        highlighted("b")
        assertEquals(listOf("b:list-navigation"), log)
        assertEquals(Key.DirectionDown, (events.single() as KeyEvent).key)
    }

    @Test
    fun aHighlightTheOwnerDoesNotPassBackStays() = runComposeUiTest {
        list(ListFocus.Virtual)
        accept = false
        onNodeWithTag("input").requestFocus()
        key("input", Key.DirectionDown)
        highlighted("a")
        onNodeWithTag("c").performMouseInput { click() }
        waitForIdle()
        highlighted("a")
        assertEquals(listOf("b:list-navigation", "c:item-press"), log)
    }

    @Test
    fun theOwnerMovesTheHighlightWithoutTakingFocus() = runComposeUiTest {
        list()
        onNodeWithTag("input").requestFocus()
        owned = "c"
        waitForIdle()
        highlighted("c")
        onNodeWithTag("input").assertIsFocused()
        assertEquals(emptyList(), log)
    }

    @Test
    fun focusFollowsOnceTheOwnerAnswersAndWhenTheOwnerMovesAFocusedList() = runComposeUiTest {
        list()
        onNodeWithTag("a").requestFocus()
        waitForIdle()
        key("a", Key.DirectionDown)
        highlighted("b")
        onNodeWithTag("b").assertIsFocused()
        owned = "c"
        waitForIdle()
        highlighted("c")
        onNodeWithTag("c").assertIsFocused()
        assertEquals(listOf("b:list-navigation"), log)
    }

    @Test
    fun aRefusedKeyMovesNeitherHighlightNorFocus() = runComposeUiTest {
        list()
        accept = false
        onNodeWithTag("a").requestFocus()
        waitForIdle()
        key("a", Key.DirectionDown)
        highlighted("a")
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun focusFollowsAProgrammaticChangeAnsweredByTheOwner() = runComposeUiTest {
        list()
        onNodeWithTag("input").requestFocus()
        val _ = runOnIdle { controller.highlight("c") }
        waitForIdle()
        highlighted("c")
        // As uncontrolled: `highlight` in Real mode takes focus along.
        onNodeWithTag("c").assertIsFocused()
        assertEquals(listOf("c:imperative"), log)
    }

    @Test
    fun cancelRefusesWhileUncontrolled() = runComposeUiTest {
        list(ListFocus.Virtual, initial = null)
        cancel = true
        onNodeWithTag("input").requestFocus()
        key("input", Key.DirectionDown)
        assertEquals(null, controller.highlighted)
        assertEquals(listOf("a:list-navigation"), log)
    }

    @Test
    fun nullIsUncontrolledUntilTheOwnerStoresTheFirstKey() = runComposeUiTest {
        list(ListFocus.Virtual, initial = null)
        onNodeWithTag("input").requestFocus()
        key("input", Key.DirectionDown)
        highlighted("a")
        assertEquals("a", owned)
        accept = false
        key("input", Key.DirectionDown)
        highlighted("a")
    }

    private fun ComposeUiTest.nothingHighlighted() {
        onAllNodes(SemanticsMatcher.keyIsDefined(OptionListSemantics.Highlighted)).assertCountEquals(0)
        assertEquals(null, controller.highlighted)
    }

    @Test
    fun aControlledNullShowsNoHighlightWhateverIsDone() = runComposeUiTest {
        controlled = true
        accept = false
        list(initial = null, fallback = "b")
        nothingHighlighted()
        onNodeWithTag("a").requestFocus()
        waitForIdle()
        for (key in listOf(Key.DirectionDown, Key.MoveEnd, Key.MoveHome, Key.DirectionUp)) key("a", key)
        nothingHighlighted()
        onNodeWithTag("c").performMouseInput { click() }
        waitForIdle()
        val _ = runOnIdle { controller.highlight("b") }
        val moved = runOnIdle { controller.moveToFirst() }
        waitForIdle()
        nothingHighlighted()
        assertEquals("a", moved)
    }

    @Test
    fun aControlledNullStaysWhileTheItemsChange() = runComposeUiTest {
        controlled = true
        accept = false
        list(ListFocus.Virtual, initial = null)
        onNodeWithTag("input").requestFocus()
        for (next in listOf(listOptionsOf(), listOptionsOf("x", "y"), listOptionsOf("a", "b", "c"))) {
            items = next
            waitForIdle()
            nothingHighlighted()
        }
        query = "c"
        waitForIdle()
        nothingHighlighted()
        query = ""
        key("input", Key.DirectionDown)
        nothingHighlighted()
        assertEquals(listOf("a:list-navigation"), log)
    }

    @Test
    fun aRealFocusListStaysWithoutAHighlightWhenTheFocusedOptionGoes() = runComposeUiTest {
        controlled = true
        accept = false
        list(initial = null)
        onNodeWithTag("b").requestFocus()
        waitForIdle()
        items = listOptionsOf("a", "c")
        waitForIdle()
        nothingHighlighted()
        items = listOptionsOf("x", "y")
        waitForIdle()
        nothingHighlighted()
    }

    @Test
    fun theOwnersKeySurvivesTheItemsChangingUnderIt() = runComposeUiTest {
        controlled = true
        list(ListFocus.Virtual, initial = "b")
        items = listOptionsOf("a", "c")
        waitForIdle()
        onAllNodes(SemanticsMatcher.keyIsDefined(OptionListSemantics.Highlighted)).assertCountEquals(0)
        assertEquals("b", controller.highlighted)
        items = listOptionsOf("a", "b", "c")
        waitForIdle()
        highlighted("b")
        owned = null
        waitForIdle()
        nothingHighlighted()
        assertEquals(emptyList(), log)
    }

    @Test
    fun switchingTheModeOnScreenKeepsOrTakesTheOwnersValue() = runComposeUiTest {
        controlled = false
        list(ListFocus.Virtual, initial = "c", fallback = "b")
        // Uncontrolled: the owner's value is not read.
        highlighted("b")
        controlled = true
        waitForIdle()
        highlighted("c")
        accept = false
        onNodeWithTag("input").requestFocus()
        key("input", Key.DirectionUp)
        highlighted("c")
        controlled = false
        waitForIdle()
        highlighted("c")
        key("input", Key.DirectionUp)
        highlighted("b")
        owned = null
        controlled = true
        waitForIdle()
        nothingHighlighted()
    }

    private fun ComposeUiTest.startOver(initial: String?) {
        owned = initial
        round++
        waitForIdle()
    }

    /**
     * Runs [block] for every way to refuse: not passing the key back, or canceling, which also works uncontrolled. One
     * test run for all of them: on the web a run only returns a promise, so a second one cannot wait for it.
     */
    private fun refusals(block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        accept = false
        list(initial = "a", fallback = "a")
        for ((isControlled, cancels, selecting) in listOf(
            Triple(true, false, false),
            Triple(true, false, true),
            Triple(true, true, true),
            Triple(false, true, false),
            Triple(false, true, true),
        )) {
            controlled = isControlled
            cancel = cancels
            selects = selecting
            startOver("a")
            block()
        }
    }

    private fun ComposeUiTest.asked(expected: String, action: ComposeUiTest.() -> Unit) {
        log.clear()
        action()
        waitForIdle()
        assertEquals(listOf(expected), log, "controlled=$controlled cancel=$cancel selection=$selects")
        highlighted("a")
    }

    @Test
    fun aRefusedPressAsksOnce() = refusals {
        // The release in the same frame as the press: the click comes before the focus.
        asked("c:item-press") { onNodeWithTag("c").performMouseInput { click() } }
        // Focus is on `c` already, so there is the click alone.
        asked("c:item-press") { onNodeWithTag("c").performMouseInput { click() } }
        // Held for a while: the focus comes before the click.
        asked("b:item-press") {
            onNodeWithTag("b").performMouseInput {
                moveTo(center)
                press()
            }
            waitForIdle()
            onNodeWithTag("b").performMouseInput { release() }
        }
        asked("c:item-press") {
            onNodeWithTag("b").performMouseInput { exit() }
            onNodeWithTag("c").performTouchInput { click() }
        }
    }

    @Test
    fun aRefusedClickOfAScreenReaderAsksOnce() = refusals {
        // Without a selection an option has no click action.
        if (selects) asked("c:item-press") { onNodeWithTag("c").performSemanticsAction(SemanticsActions.OnClick) }
    }

    @Test
    fun aRefusedKeyAsksOnce() = refusals {
        onNodeWithTag("a").requestFocus()
        waitForIdle()
        asked("b:list-navigation") { key("a", Key.DirectionDown) }
        asked("c:list-navigation") { key("a", Key.MoveEnd) }
        asked("c:typeahead") { key("a", Key.C) }
    }

    @Test
    fun aRefusedFocusAsksOnceEachTimeFocusComes() = runComposeUiTest {
        controlled = true
        accept = false
        list(initial = null)
        for (cancels in listOf(false, true)) {
            cancel = cancels
            startOver(null)
            repeat(2) {
                log.clear()
                onNodeWithTag("a").requestFocus()
                waitForIdle()
                assertEquals(listOf("a:item-focus"), log, "cancel=$cancels")
                nothingHighlighted()
                onNodeWithTag("input").requestFocus()
                waitForIdle()
            }
        }
    }

    @Test
    fun clearingThroughTheControllerClearsAControlledHighlight() = runComposeUiTest {
        list(ListFocus.Virtual)
        val _ = runOnIdle { controller.highlight(null) }
        waitForIdle()
        assertEquals(null, controller.highlighted)
        assertEquals(listOf("null:imperative"), log)
    }
}
