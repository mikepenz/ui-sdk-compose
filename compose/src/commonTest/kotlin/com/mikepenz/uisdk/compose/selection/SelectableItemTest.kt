package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.selection.SelectionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SelectableItemTest {
    private val keys = listOf("a", "b", "c", "d", "e")

    private fun androidx.compose.ui.test.ComposeUiTest.clickWith(tag: String, mod: Key) {
        onNodeWithTag(tag).performKeyInput { keyDown(mod) }
        onNodeWithTag(tag).performMouseInput { click() }
        onNodeWithTag(tag).performKeyInput { keyUp(mod) }
        waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Items(s: com.mikepenz.uisdk.core.selection.SelectionState<String>, enabled: (String) -> Boolean = { true }) {
        Column {
            keys.forEach { k -> Box(Modifier.testTag(k).size(20.dp).selectableItem(s, k, disabled = !(enabled(k)))) }
        }
    }

    @Test
    fun plainClickChoosesAndReplaces() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("b").performMouseInput { click() }
        onNodeWithTag("b").assertIsSelected()
        onNodeWithTag("d").performMouseInput { click() }
        onNodeWithTag("b").assertIsNotSelected()
        onNodeWithTag("d").assertIsSelected()
        assertEquals(listOf("d"), sel)
    }

    @Test
    fun aModifierTheWindowStillHoldsDoesNotReachAClick() = runComposeUiTest {
        // Shift released while focus was outside the composition: the window never hears of it.
        // The modifiers come from a real pointer event: no constructor of theirs is common to all platforms.
        var held: PointerKeyboardModifiers? = null
        val stale = object : WindowInfo {
            override val isWindowFocused: Boolean = true
            override val keyboardModifiers: PointerKeyboardModifiers get() = checkNotNull(held)
        }
        var probing by mutableStateOf(true)
        var sel: List<String> = emptyList()
        setContent {
            if (probing) {
                Box(
                    Modifier.size(20.dp).testTag("probe").focusable().pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val modifiers = awaitPointerEvent().keyboardModifiers
                                if (modifiers.isShiftPressed) held = modifiers
                            }
                        }
                    },
                )
            } else {
                CompositionLocalProvider(LocalWindowInfo provides stale) {
                    Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v }))
                }
            }
        }
        onNodeWithTag("probe").requestFocus()
        onNodeWithTag("probe").performKeyInput { keyDown(Key.ShiftLeft) }
        onNodeWithTag("probe").performMouseInput { click() }
        onNodeWithTag("probe").performKeyInput { keyUp(Key.ShiftLeft) }
        assertTrue(checkNotNull(held).isShiftPressed)
        probing = false
        waitForIdle()
        onNodeWithTag("b").performMouseInput { click() }
        onNodeWithTag("d").performMouseInput { click() }
        assertEquals(listOf("d"), sel)
    }

    @Test
    fun ctrlClickToggles() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performMouseInput { click() }
        clickWith("c", Key.CtrlLeft)
        assertEquals(listOf("a", "c"), sel)
        clickWith("a", Key.CtrlLeft)
        assertEquals(listOf("c"), sel)
    }

    @Test
    fun metaClickToggles() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performMouseInput { click() }
        clickWith("b", Key.MetaLeft)
        assertEquals(listOf("a", "b"), sel)
    }

    @Test
    fun shiftClickExtendsFromTheAnchorBothWays() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("b").performMouseInput { click() }
        clickWith("d", Key.ShiftLeft)
        assertEquals(listOf("b", "c", "d"), sel)
        clickWith("a", Key.ShiftLeft)
        assertEquals(listOf("b", "a"), sel, "extending from the same anchor replaces the range (anchor first)")
    }

    @Test
    fun touchTapToggles() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performTouchInput { click() }
        onNodeWithTag("c").performTouchInput { click() }
        assertEquals(listOf("a", "c"), sel)
        onNodeWithTag("a").performTouchInput { click() }
        assertEquals(listOf("c"), sel)
    }

    @Test
    fun reasonAndSourceDescribeThePress() = runComposeUiTest {
        val seen = mutableListOf<Pair<SelectionReason, ChangeSource>>()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { _, d -> seen += d.reason to d.source })) }
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("b").performTouchInput { click() }
        assertEquals(listOf(SelectionReason.ItemPress to ChangeSource.Mouse, SelectionReason.ItemPress to ChangeSource.Touch), seen)
    }

    @Test
    fun singleModeAlwaysChoosesOne() = runComposeUiTest {
        setContent { Items(rememberSelection(keys)) }
        onNodeWithTag("a").performMouseInput { click() }
        clickWith("c", Key.CtrlLeft)
        onNodeWithTag("a").assertIsNotSelected()
        onNodeWithTag("c").assertIsSelected()
        clickWith("e", Key.ShiftLeft)
        onNodeWithTag("c").assertIsNotSelected()
        onNodeWithTag("e").assertIsSelected()
    }

    @Test
    fun unselectableItemsIgnoreThePressAndExposeDisabled() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(keys, multiple = true, selectable = { it != "b" }, onValueChange = { v, _ -> sel = v })
            Items(s, enabled = { it != "b" })
        }
        onNodeWithTag("b").assertIsNotEnabled()
        onNodeWithTag("b").performMouseInput { click() }
        assertEquals(emptyList(), sel)
        onNodeWithTag("a").performMouseInput { click() }
        clickWith("d", Key.ShiftLeft)
        assertEquals(listOf("a", "c", "d"), sel, "ranges skip unselectable keys")
    }

    @Test
    fun uncontrolledCancelKeepsTheOldValue() = runComposeUiTest {
        setContent { Items(rememberSelection(keys, onValueChange = { _, d -> d.cancel() })) }
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("a").assertIsNotSelected()
    }

    @Test
    fun controlledSelectionOnlyChangesWhenTheOwnerAppliesIt() = runComposeUiTest {
        var value by mutableStateOf(listOf("a"))
        var requested: List<String>? = null
        setContent {
            Items(rememberSelection(keys, multiple = true, value = value, onValueChange = { v, _ -> requested = v }))
        }
        onNodeWithTag("a").assertIsSelected()
        onNodeWithTag("c").performMouseInput { click() }
        assertEquals(listOf("c"), requested)
        onNodeWithTag("c").assertIsNotSelected()
        value = listOf("c")
        waitForIdle()
        onNodeWithTag("c").assertIsSelected()
        onNodeWithTag("a").assertIsNotSelected()
    }

    @Test
    fun defaultValueSeedsTheUncontrolledState() = runComposeUiTest {
        setContent { Items(rememberSelection(keys, multiple = true, defaultValue = listOf("b", "e"))) }
        onNodeWithTag("b").assertIsSelected()
        onNodeWithTag("e").assertIsSelected()
        onNodeWithTag("a").assertIsNotSelected()
    }

    @Test
    fun accessibilityClickActionSelects() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("c").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("c"), sel)
        onNodeWithTag("c").assertIsSelected()
    }

    @Test
    fun selectionKeysHandleSpaceSelectAllAndEscape() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })
            Column(Modifier.testTag("host").focusable().selectionKeys(s) { "b" }) {
                keys.forEach { k -> Box(Modifier.size(10.dp).selectableItem(s, k)) }
            }
        }
        onNodeWithTag("host").requestFocus()
        press(Key.Spacebar)
        assertEquals(listOf("b"), sel)
        press(Key.A, ctrl = true)
        assertEquals(keys.sorted(), sel.sorted())
        press(Key.A, ctrl = true)
        assertEquals(emptyList(), sel, "select all again deselects")
        press(Key.A, meta = true)
        assertEquals(5, sel.size)
        press(Key.Escape)
        assertEquals(emptyList(), sel)
    }
}
