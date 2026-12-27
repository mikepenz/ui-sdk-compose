package com.mikepenz.uisdk.compose.typeahead

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.testKeyDown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class TypeaheadTest {
    private val labels = listOf("Apple", "Banana", "Cherry", "Blueberry", "Cranberry")

    private class Harness {
        var now = 0L
        var current by mutableIntStateOf(-1)
        val matches = mutableListOf<Int>()
        val bubbled = mutableListOf<Key>()
        var disabled: Set<Int> = emptySet()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.setup(h: Harness, enabled: Boolean = true) {
        val fr = FocusRequester()
        setContent {
            val typeahead = rememberTypeahead(delay = 500.milliseconds, clock = { h.now })
            // Sized: Android cannot focus a window whose content is empty, so no key would arrive.
            Box(
                Modifier.testTag("list")
                    .size(20.dp)
                    .onKeyEvent { if (it.type == KeyEventType.KeyDown) h.bubbled += it.key; false }
                    .typeaheadTarget(
                        state = typeahead,
                        labels = labels,
                        currentIndex = h.current,
                        isDisabled = { it in h.disabled },
                        disabled = !enabled,
                    ) { i ->
                        h.matches += i
                        h.current = i
                    }
                    .focusRequester(fr)
                    .focusable(),
            )
        }
        runOnIdle { fr.requestFocus() }
    }

    @Test
    fun typingALetterMovesToTheFirstPrefixMatch() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput { pressKey(Key.C) }
        assertEquals(listOf(2), h.matches)
    }

    @Test
    fun repeatingTheSameLetterCyclesThroughMatches() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput { pressKey(Key.B) }
        waitForIdle()
        onNodeWithTag("list").performKeyInput { pressKey(Key.B) }
        waitForIdle()
        onNodeWithTag("list").performKeyInput { pressKey(Key.B) }
        assertEquals(listOf(1, 3, 1), h.matches)
    }

    @Test
    fun multiCharacterQueryNarrowsAndResetsAfterPause() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput {
            pressKey(Key.B)
            pressKey(Key.L)
        }
        assertEquals(listOf(1, 3), h.matches)
        h.now += 1000
        onNodeWithTag("list").performKeyInput { pressKey(Key.C) }
        // new query "c" starts after the current item (Blueberry) and wraps to Cherry
        assertEquals(listOf(1, 3, 4), h.matches)
    }

    @Test
    fun disabledItemsAreSkipped() = runComposeUiTest {
        val h = Harness()
        h.disabled = setOf(2)
        setup(h)
        onNodeWithTag("list").performKeyInput { pressKey(Key.C) }
        assertEquals(listOf(4), h.matches)
    }

    @Test
    fun controlAndMetaChordsAreIgnoredAndNotConsumed() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput {
            withKeyDown(Key.CtrlLeft) { pressKey(Key.C) }
            withKeyDown(Key.MetaLeft) { pressKey(Key.C) }
        }
        assertTrue(h.matches.isEmpty())
        assertTrue(Key.C in h.bubbled)
    }

    @Test
    fun handledCharactersAreConsumedUnhandledKeysBubble() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput {
            pressKey(Key.C)
            pressKey(Key.DirectionDown)
        }
        assertTrue(Key.C !in h.bubbled, "typeahead consumed the character")
        assertTrue(Key.DirectionDown in h.bubbled, "navigation keys keep bubbling")
    }

    @Test
    fun spaceOnlyContinuesAnActiveQuery() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput { pressKey(Key.Spacebar) }
        assertTrue(Key.Spacebar in h.bubbled, "Space with no query activates the item, so it must bubble")
        h.bubbled.clear()
        onNodeWithTag("list").performKeyInput { pressKey(Key.C) }
        onNodeWithTag("list").performKeyInput { pressKey(Key.Spacebar) }
        assertTrue(Key.Spacebar !in h.bubbled, "Space within a query is typed, not activated")
    }

    @Test
    fun disabledModifierDoesNothing() = runComposeUiTest {
        val h = Harness()
        setup(h, enabled = false)
        onNodeWithTag("list").performKeyInput { pressKey(Key.C) }
        assertTrue(h.matches.isEmpty())
        assertTrue(Key.C in h.bubbled)
    }

    @Test
    fun keyDownWithoutACodePointFeedsTheBuffer() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput { keyDown(Key.A); keyUp(Key.A) }
        waitForIdle()
        assertEquals(listOf(0), h.matches)
        h.now += 1000
        onNodeWithTag("list").performKeyInput { keyDown(Key.B); keyUp(Key.B) }
        assertEquals(listOf(0, 1), h.matches)
    }

    @Test
    fun typingAThenBInSequenceQueriesTheCombinedBuffer() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput { pressKey(Key.B); pressKey(Key.A) }
        assertEquals(listOf(1, 1), h.matches, "query 'ba' keeps matching Banana")
    }

    @Test
    fun shiftedLettersAreTypeaheadCharactersAndMatchCaseInsensitively() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.C) } }
        assertEquals(listOf(2), h.matches)
        assertTrue(Key.C !in h.bubbled)
    }

    @Test
    fun altChordsAreIgnored() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput { withKeyDown(Key.AltLeft) { pressKey(Key.C) } }
        assertTrue(h.matches.isEmpty())
        assertTrue(Key.C in h.bubbled)
    }

    @Test
    fun nonPrintableKeysNeverTypeahead() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
            pressKey(Key.Escape)
            pressKey(Key.F1)
            pressKey(Key.Tab)
        }
        assertTrue(h.matches.isEmpty())
        assertTrue(Key.Enter in h.bubbled && Key.Escape in h.bubbled)
    }

    @Test
    fun digitsStartAQuery() = runComposeUiTest {
        val h = Harness()
        val numbers = listOf("10 apples", "2 pears", "3 plums")
        val fr = FocusRequester()
        setContent {
            val typeahead = rememberTypeahead(delay = 500.milliseconds, clock = { h.now })
            // Sized: Android cannot focus a window whose content is empty, so no key would arrive.
            Box(
                Modifier.testTag("list")
                    .size(20.dp)
                    .typeaheadTarget(typeahead, numbers, -1) { h.matches += it }
                    .focusRequester(fr)
                    .focusable(),
            )
        }
        runOnIdle { fr.requestFocus() }
        onNodeWithTag("list").performKeyInput { pressKey(Key.Three) }
        assertEquals(listOf(2), h.matches)
    }

    private fun noCodePoint(key: Key, shift: Boolean = false, ctrl: Boolean = false, alt: Boolean = false) =
        testKeyDown(key, shift = shift, ctrl = ctrl, alt = alt)

    @Test
    fun eventsReportingNoCodePointStillFeedTheBuffer() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyPress(noCodePoint(Key.B))
        onNodeWithTag("list").performKeyPress(noCodePoint(Key.B))
        h.now += 1000
        onNodeWithTag("list").performKeyPress(noCodePoint(Key.C, shift = true))
        assertEquals(listOf(1, 3, 4), h.matches)
        assertTrue(Key.B !in h.bubbled, "consumed")
    }

    @Test
    fun eventsReportingNoCodePointIgnoreChordsAndNonPrintableKeys() = runComposeUiTest {
        val h = Harness()
        setup(h)
        onNodeWithTag("list").performKeyPress(noCodePoint(Key.C, ctrl = true))
        onNodeWithTag("list").performKeyPress(noCodePoint(Key.C, alt = true))
        onNodeWithTag("list").performKeyPress(noCodePoint(Key.DirectionDown))
        onNodeWithTag("list").performKeyPress(noCodePoint(Key.Enter))
        assertTrue(h.matches.isEmpty())
        assertTrue(Key.C in h.bubbled && Key.DirectionDown in h.bubbled)
    }
}
