package com.mikepenz.uisdk.components.roving

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A tab list of an app's own on a [RovingRegistry]: its items register themselves. */
@OptIn(ExperimentalTestApi::class)
class RovingRegistryTest {
    private var values by mutableStateOf(listOf("a", "b", "c"))
    private var selected by mutableStateOf("b")
    private val pressed = mutableListOf<Pair<String, ChangeSource>>()
    private val moves = mutableListOf<Any?>()
    private var registry: RovingRegistry? = null

    private fun ComposeUiTest.tabs(
        loop: Boolean = false,
        keepsLastFocused: Boolean = true,
        follow: Boolean = false,
        disabled: String? = null,
    ) {
        setContent {
            val own = rememberRovingRegistry(
                loop = loop,
                preferredValue = selected,
                onMove = { value ->
                    moves += value
                    if (follow && value != disabled) selected = value as String
                },
                remember = keepsLastFocused,
            )
            registry = own
            Column {
                Box(Modifier.testTag("before").size(20.dp).focusable())
                Row(Modifier.rovingRegistry(own)) {
                    values.forEach { value ->
                        key(value) {
                            Box(
                                Modifier
                                    .testTag(value)
                                    .press(disabled = !(value != disabled), focusable = false) {
                                        pressed += value to it
                                        selected = value
                                    }
                                    .rovingRegistryItem(own, value, disabled = value == disabled)
                                    .size(40.dp),
                            )
                        }
                    }
                }
                Box(Modifier.testTag("after").size(20.dp).focusable())
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.focused(tag: String): Boolean = onNodeWithTag(tag).hasFocus()

    @Test
    fun oneTabStopOnThePreferredItemAndArrowsHomeEndMove() = runComposeUiTest {
        tabs()
        onNodeWithTag("before").focus()
        press(Key.Tab)
        assertTrue(focused("b"))
        press(Key.DirectionRight)
        assertTrue(focused("c"))
        press(Key.DirectionRight)
        assertTrue(focused("c"), "no loop")
        press(Key.MoveHome)
        assertTrue(focused("a"))
        press(Key.MoveEnd)
        assertTrue(focused("c"))
        press(Key.Tab)
        assertTrue(focused("after"), "the group is one stop")
        // A key at an end leaves focus where it is and still reports the item.
        assertEquals(listOf<Any?>("c", "c", "a", "c"), moves)
    }

    @Test
    fun theArrowsWrapWithLoopAndSelectionCanFollow() = runComposeUiTest {
        tabs(loop = true, follow = true)
        onNodeWithTag("b").focus()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        assertTrue(focused("a"))
        assertEquals("a", selected)
    }

    @Test
    fun aDisabledItemIsReachedButNeitherPreferredNorPressed() = runComposeUiTest {
        selected = "none"
        tabs(disabled = "a")
        onNodeWithTag("before").focus()
        press(Key.Tab)
        assertTrue(focused("b"))
        assertNotNull(onNodeWithTag("a").prop(SemanticsProperties.Disabled))
        press(Key.DirectionLeft)
        assertTrue(focused("a"))
        press(Key.Enter)
        assertEquals(emptyList(), pressed)
    }

    @Test
    fun aPressFocusesTheItemAndEnterActivatesIt() = runComposeUiTest {
        tabs()
        onNodeWithTag("c").performMouseInput { click() }
        waitForIdle()
        assertTrue(focused("c"))
        press(Key.DirectionLeft)
        press(Key.Enter)
        assertEquals(listOf("c" to ChangeSource.Mouse, "b" to ChangeSource.Keyboard), pressed)
    }

    @Test
    fun focusByValue() = runComposeUiTest {
        tabs()
        assertTrue(runOnIdle { registry!!.focus("c") })
        waitForIdle()
        assertTrue(focused("c"))
        assertFalse(runOnIdle { registry!!.focus("nope") })
        waitForIdle()
        assertTrue(focused("c"))
    }

    @Test
    fun theLastFocusedItemKeepsTheStop() = runComposeUiTest {
        tabs()
        onNodeWithTag("b").focus()
        press(Key.DirectionRight)
        press(Key.Tab)
        press(Key.Tab, shift = true)
        assertTrue(focused("c"))
    }

    @Test
    fun withoutRememberThePreferredValueKeepsTheStop() = runComposeUiTest {
        tabs(keepsLastFocused = false)
        onNodeWithTag("b").focus()
        press(Key.DirectionRight)
        press(Key.Tab)
        press(Key.Tab, shift = true)
        assertTrue(focused("b"))
    }

    @Test
    fun itemsFollowTheLayoutOrderWhenTheyChange() = runComposeUiTest {
        values = listOf("a", "c")
        selected = "a"
        tabs()
        values = listOf("a", "b", "c")
        waitForIdle()
        onNodeWithTag("a").focus()
        press(Key.DirectionRight)
        assertTrue(focused("b"), "registered last, laid out second")
        values = listOf("a", "c")
        waitForIdle()
        onNodeWithTag("a").focus()
        press(Key.DirectionRight)
        assertTrue(focused("c"))
    }
}
