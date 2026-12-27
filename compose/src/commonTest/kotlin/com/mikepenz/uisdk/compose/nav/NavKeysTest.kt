package com.mikepenz.uisdk.compose.nav

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NavKeysTest {
    /** Runs [block] against a focused element, then [verify] on what it reported. Returned so wasmJs waits for it. */
    private fun capture(block: ComposeUiTest.() -> Unit, verify: (List<NavEvent>) -> Unit) = runComposeUiTest {
        val events = mutableListOf<NavEvent>()
        setContent {
            Box(Modifier.testTag("t").size(10.dp).focusable().onPreviewNavKey { events += it; false })
        }
        onNodeWithTag("t").requestFocus()
        block()
        verify(events)
    }

    @Test
    fun navigationKeysMap() = capture({
            pressAll(listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight))
            pressAll(listOf(Key.MoveHome, Key.MoveEnd, Key.PageUp, Key.PageDown))
            pressAll(listOf(Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.Escape, Key.Tab, Key.Backspace, Key.Delete, Key.F2))
        }) { e ->
        val keys = e.map { it.key }.filter { it != NavKey.Other }
        assertEquals(
            listOf(
                NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight,
                NavKey.Home, NavKey.End, NavKey.PageUp, NavKey.PageDown,
                NavKey.Enter, NavKey.Enter, NavKey.Space, NavKey.Escape, NavKey.Tab, NavKey.Backspace, NavKey.Delete, NavKey.F2,
            ),
            keys,
        )
    }

    @Test
    fun modifiersAreReported() = capture({
            press(Key.DirectionDown, shift = true)
            press(Key.DirectionDown, ctrl = true)
            press(Key.DirectionDown, meta = true)
            press(Key.DirectionDown, alt = true)
        }) { e ->
        val arrows = e.filter { it.key == NavKey.ArrowDown }
        assertEquals(4, arrows.size)
        assertTrue(arrows[0].shift && !arrows[0].primary)
        assertTrue(arrows[1].ctrl && arrows[1].primary && !arrows[1].meta)
        assertTrue(arrows[2].meta && arrows[2].primary && !arrows[2].ctrl)
        assertTrue(arrows[3].alt && !arrows[3].primary)
    }

    @Test
    fun lettersAndChordsAreCharacters() = capture({
            press(Key.X)
            press(Key.A, ctrl = true)
            press(Key.NumPadMultiply)
        }) { e ->
        val chars = e.filter { it.key == NavKey.Character }
        assertEquals(3, chars.size)
        assertTrue(chars[0].isChar('x') && chars[0].isTypedCharacter)
        assertTrue(chars[1].isChar('a') && chars[1].primary)
        assertEquals('*'.code, chars[2].codePoint)
    }

    @Test
    fun onlyKeyDownIsReportedOncePerPress() = capture({
            press(Key.DirectionDown)
        }) { e ->
        assertEquals(1, e.count { it.key == NavKey.ArrowDown })
    }

    @Test
    fun consumingHandlerStopsTheKey() = runComposeUiTest {
        var reached = false
        setContent {
            Box(
                Modifier.testTag("t").size(10.dp).focusable()
                    .onNavKey {
                        reached = true
                        true
                    }
                    .onPreviewNavKey { it.key == NavKey.Space },
            )
        }
        onNodeWithTag("t").requestFocus()
        press(Key.Spacebar)
        assertFalse(reached, "preview handler consumed Space before the child saw it")
        press(Key.DirectionDown)
        assertTrue(reached)
    }
}
