package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.compose.focus.rememberRovingFocus
import com.mikepenz.uisdk.compose.focus.rovingFocusGroup
import com.mikepenz.uisdk.compose.focus.rovingFocusItem
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.compose.selection.selectableItem
import com.mikepenz.uisdk.core.selection.createSelection
import kotlin.test.Test
import kotlin.test.assertEquals

// region link-selection-binding
@Composable
fun TagList(tags: List<String>) {
    // The bindings: the core state machines, kept in snapshot state.
    val selection = rememberSelection(keys = tags, multiple = true)
    val focus = rememberRovingFocus(keys = tags)

    // Your design: read the state and draw it. The modifiers carry the behavior.
    Column(Modifier.rovingFocusGroup(focus, selection)) {
        tags.forEach { tag ->
            val selected = selection.isSelected(tag)
            BasicText(
                if (selected) "● $tag" else "○ $tag",
                Modifier.rovingFocusItem(focus, tag).selectableItem(selection, tag).testTag(tag),
            )
        }
    }
}
// endregion link-selection-binding

@OptIn(ExperimentalTestApi::class)
class SnippetsLinkTest {
    @Test
    fun coreRules() {
        // region link-selection-core
        val selection = createSelection(order = { listOf("Apple", "Banana", "Cherry") }, multiple = { true })

        selection.press("Apple") // plain click
        selection.press("Cherry", shift = true) // Shift+click: the range from the anchor
        assertEquals(listOf("Apple", "Banana", "Cherry"), selection.selected)

        selection.press("Banana", primary = true) // Ctrl/Cmd+click: toggle one
        assertEquals(listOf("Apple", "Cherry"), selection.selected)
        // endregion link-selection-core
    }

    @Test
    fun tagListWithRealInput() = runComposeUiTest {
        // region link-selection-app
        setContent { TagList(listOf("Apple", "Banana", "Cherry")) }
        // endregion link-selection-app
        onNodeWithTag("Apple").performMouseInput { click() }.assertIsSelected()
        onNodeWithTag("Banana").assertIsNotSelected()

        onNodeWithTag("Apple").requestFocus().performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Spacebar)
        }
        onNodeWithTag("Banana").assertIsSelected()
        onNodeWithTag("Apple").assertIsSelected()
    }
}
