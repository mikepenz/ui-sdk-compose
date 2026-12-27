package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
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
import com.mikepenz.uisdk.core.selection.SelectionState
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ToggleOnPressTest {
    private val keys = listOf("a", "b", "c", "d", "e")

    @Composable
    private fun Items(s: SelectionState<String>, override: Boolean? = null) {
        Column {
            keys.forEach { k -> Box(Modifier.testTag(k).size(20.dp).selectableItem(s, k, toggleOnPress = override)) }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.clickWith(tag: String, mod: Key) {
        onNodeWithTag(tag).performKeyInput { keyDown(mod) }
        onNodeWithTag(tag).performMouseInput { click() }
        onNodeWithTag(tag).performKeyInput { keyUp(mod) }
        waitForIdle()
    }

    @Test
    fun plainClickTogglesOnAndOff() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, toggleOnPress = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("c").performMouseInput { click() }
        assertEquals(listOf("a", "c"), sel)
        onNodeWithTag("a").performMouseInput { click() }
        assertEquals(listOf("c"), sel)
    }

    @Test
    fun shiftClickStillExtendsARange() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, toggleOnPress = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("b").performMouseInput { click() }
        clickWith("d", Key.ShiftLeft)
        assertEquals(listOf("b", "c", "d"), sel)
    }

    @Test
    fun ctrlClickStillToggles() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, toggleOnPress = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performMouseInput { click() }
        clickWith("c", Key.CtrlLeft)
        assertEquals(listOf("a", "c"), sel)
        clickWith("a", Key.CtrlLeft)
        assertEquals(listOf("c"), sel)
    }

    @Test
    fun singleModeIsUnaffected() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, toggleOnPress = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("a").performMouseInput { click() }
        assertEquals(listOf("a"), sel)
        onNodeWithTag("b").performMouseInput { click() }
        assertEquals(listOf("b"), sel)
    }

    @Test
    fun touchTapsToggle() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, toggleOnPress = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performTouchInput { click() }
        onNodeWithTag("b").performTouchInput { click() }
        onNodeWithTag("a").performTouchInput { click() }
        assertEquals(listOf("b"), sel)
    }

    @Test
    fun accessibilityClickTogglesToo() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, toggleOnPress = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("c").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithTag("d").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithTag("c").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("d"), sel)
    }

    @Test
    fun spaceTogglesTheFocusedItem() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(keys, multiple = true, toggleOnPress = true, onValueChange = { v, _ -> sel = v })
            Column(Modifier.testTag("host").focusable().selectionKeys(s) { "b" }) {
                keys.forEach { k -> Box(Modifier.size(10.dp).selectableItem(s, k)) }
            }
        }
        onNodeWithTag("host").requestFocus()
        press(Key.Spacebar)
        assertEquals(listOf("b"), sel)
        press(Key.Spacebar)
        assertEquals(emptyList(), sel)
    }

    @Test
    fun defaultKeepsTheFileManagerRule() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("b").performMouseInput { click() }
        assertEquals(listOf("b"), sel)
    }

    @Test
    fun modifierOverrideBeatsTheStateOption() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Items(rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v }), override = true) }
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("b").performMouseInput { click() }
        assertEquals(listOf("a", "b"), sel)
    }

    @Test
    fun theOptionCanChangeBetweenRecompositions() = runComposeUiTest {
        var sel: List<String> = emptyList()
        var toggle by mutableStateOf(false)
        setContent { Items(rememberSelection(keys, multiple = true, toggleOnPress = toggle, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("a").performMouseInput { click() }
        onNodeWithTag("b").performMouseInput { click() }
        assertEquals(listOf("b"), sel)
        toggle = true
        waitForIdle()
        onNodeWithTag("c").performMouseInput { click() }
        assertEquals(listOf("b", "c"), sel)
    }
}
