package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.list.InlineEditReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class InlineEditTest {
    private class Store(vararg pairs: Pair<String, String>) {
        val values = mutableStateOf(mapOf(*pairs))
        val commits = mutableListOf<Triple<String, String, InlineEditReason>>()
        var refuse = false
    }

    @Composable
    private fun Rows(store: Store, c: InlineEditHandle<String>) {
        Column {
            store.values.value.keys.forEach { id ->
                if (c.isEditing(id)) {
                    val field = rememberTextFieldState(c.text, c.initialSelection)
                    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { c.setText(it) } }
                    BasicTextField(field, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.testTag("input").inlineEditInput(c))
                } else {
                    Box(Modifier.testTag("row-$id").size(40.dp).semantics(mergeDescendants = true) {}.focusable().inlineEditTrigger(c, id)) {
                        BasicText(store.values.value.getValue(id))
                    }
                }
            }
            Box(Modifier.testTag("other").size(20.dp).focusable())
        }
    }

    private fun ComposeUiTest.setUp(store: Store, disabled: (String) -> Boolean = { false }, onEditing: (String?) -> Unit = {}) {
        setContent {
            val c = rememberInlineEdit<String>(
                value = { store.values.value.getValue(it) },
                commit = { id, text, d ->
                    store.commits += Triple(id, text, d.reason)
                    if (store.refuse) {
                        false
                    } else {
                        store.values.value += id to text
                        true
                    }
                },
                disabled = disabled,
                onEditingChange = onEditing,
            )
            Rows(store, c)
        }
    }

    @Test
    fun enterStartsEditingWithTheFocusedInputAndTheWholeTextSelected() = runComposeUiTest {
        val store = Store("a" to "alpha", "b" to "beta")
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("input").assertIsFocused().assertTextEquals("alpha")
    }

    @Test
    fun enterSavesTheEditedText() = runComposeUiTest {
        val store = Store("a" to "alpha")
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.F2)
        onNodeWithTag("input").performTextReplacement("omega")
        press(Key.Enter)
        assertEquals(listOf(Triple("a", "omega", InlineEditReason.EnterKey)), store.commits)
        onNodeWithTag("row-a").assertTextEquals("omega")
    }

    @Test
    fun escapeCancelsWithoutCommit() = runComposeUiTest {
        val store = Store("a" to "alpha")
        var editing: String? = null
        setUp(store, onEditing = { editing = it })
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        runOnIdle { assertEquals("a", editing) }
        onNodeWithTag("input").performTextReplacement("zzz")
        press(Key.Escape)
        assertEquals(emptyList(), store.commits)
        runOnIdle { assertNull(editing) }
        onNodeWithTag("row-a").assertTextEquals("alpha")
    }

    @Test
    fun typingACharacterStartsWithThatCharacter() = runComposeUiTest {
        val store = Store("a" to "alpha")
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.Z)
        onNodeWithTag("input").assertIsFocused().assertTextEquals("z")
    }

    @Test
    fun doubleClickStartsEditing() = runComposeUiTest {
        val store = Store("a" to "alpha")
        setUp(store)
        onNodeWithTag("row-a").performMouseInput { doubleClick() }
        onNodeWithTag("input").assertIsFocused().assertTextEquals("alpha")
    }

    @Test
    fun tabSavesWithTabReason() = runComposeUiTest {
        val store = Store("a" to "alpha")
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("input").performTextReplacement("t")
        press(Key.Tab)
        assertEquals(InlineEditReason.TabKey, store.commits.single().third)
    }

    @Test
    fun unchangedTextEndsWithoutCommit() = runComposeUiTest {
        val store = Store("a" to "alpha")
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        // Not the root: the selected text shows handles on Android, each in a root of its own.
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(emptyList(), store.commits)
        onNodeWithTag("row-a").assertTextEquals("alpha")
    }

    @Test
    fun aRefusedCommitKeepsTheEditorOpen() = runComposeUiTest {
        val store = Store("a" to "alpha")
        store.refuse = true
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("input").performTextReplacement("bad")
        press(Key.Enter)
        assertEquals(1, store.commits.size)
        onNodeWithTag("input").assertIsFocused().assertTextEquals("bad")
    }

    @Test
    fun losingFocusSavesWithFocusOutReason() = runComposeUiTest {
        val store = Store("a" to "alpha")
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("input").performTextReplacement("kept")
        onNodeWithTag("other").requestFocus()
        waitForIdle()
        assertEquals(listOf(Triple("a", "kept", InlineEditReason.FocusOut)), store.commits)
        onNodeWithTag("row-a").assertTextEquals("kept")
    }

    @Test
    fun losingFocusWithARefusedCommitRevertsTheEdit() = runComposeUiTest {
        val store = Store("a" to "alpha")
        store.refuse = true
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("input").performTextReplacement("bad")
        onNodeWithTag("other").requestFocus()
        waitForIdle()
        onNodeWithTag("row-a").assertTextEquals("alpha")
    }

    @Test
    fun disabledIdsCannotBeEdited() = runComposeUiTest {
        val store = Store("a" to "alpha", "b" to "beta")
        setUp(store, disabled = { it == "a" })
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("row-a").assertTextEquals("alpha")
        onNodeWithTag("row-b").requestFocus()
        press(Key.Enter)
        onNodeWithTag("input").assertTextEquals("beta")
    }

    @Test
    fun startingAnotherRowSavesTheCurrentEdit() = runComposeUiTest {
        val store = Store("a" to "alpha", "b" to "beta")
        lateinit var c: InlineEditHandle<String>
        setContent {
            c = rememberInlineEdit<String>(
                value = { store.values.value.getValue(it) },
                commit = { id, text, _ ->
                    store.values.value += id to text
                    true
                },
            )
            Rows(store, c)
        }
        onNodeWithTag("row-a").requestFocus()
        press(Key.Enter)
        onNodeWithTag("input").performTextReplacement("alpha2")
        runOnIdle { c.start("b") }
        waitForIdle()
        runOnIdle {
            assertEquals("b", c.editing)
            assertEquals("alpha2", store.values.value["a"])
            assertEquals("beta", c.text)
        }
    }

    @Test
    fun initialSelectionSelectsAllForEnterAndPutsTheCaretAfterATypedCharacter() = runComposeUiTest {
        val store = Store("a" to "alpha")
        lateinit var c: InlineEditHandle<String>
        setContent { c = rememberInlineEdit<String>(value = { store.values.value.getValue(it) }, commit = { _, _, _ -> true }) }
        runOnIdle {
            c.start("a")
            assertEquals("alpha", c.text)
            assertEquals(TextRange(0, 5), c.initialSelection)
            c.cancel()
            c.start("a", "q")
            assertEquals("q", c.text)
            assertEquals(TextRange(1), c.initialSelection)
        }
    }

    @Test
    fun dpadCenterStartsAnEditAndThenStaysWithTheTextField() = runComposeUiTest {
        val store = Store("a" to "alpha")
        setUp(store)
        onNodeWithTag("row-a").requestFocus()
        press(Key.DirectionCenter)
        onNodeWithTag("input").assertIsFocused()
        press(Key.DirectionCenter)
        onNodeWithTag("input").assertExists()
        assertEquals(emptyList(), store.commits)
    }
}
