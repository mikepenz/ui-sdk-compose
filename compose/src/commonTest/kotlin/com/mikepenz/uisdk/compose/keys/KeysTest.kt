package com.mikepenz.uisdk.compose.keys

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.testKeyDown
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.interaction.PointerKind
import com.mikepenz.uisdk.core.platform.KeyChord
import com.mikepenz.uisdk.core.platform.matchesShortcut
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class KeysTest {
    private class Seen {
        val events = mutableListOf<KeyEvent>()
        val chords get() = events.filter { it.isKeyDown }.map { it.toKeyChord() }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.capture(seen: Seen) {
        val fr = FocusRequester()
        setContent {
            // Sized: Android cannot focus a window whose content is empty, so no key would arrive.
            Box(
                Modifier.testTag("t")
                    .size(20.dp)
                    .onPreviewKeyEvent { seen.events += it; false }
                    .focusRequester(fr)
                    .focusable(),
            )
        }
        runOnIdle { fr.requestFocus() }
    }

    @Test
    fun namedKeysUseDomNames() = runComposeUiTest {
        val seen = Seen()
        capture(seen)
        onNodeWithTag("t").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Escape)
            pressKey(Key.DirectionDown)
            pressKey(Key.MoveHome)
            pressKey(Key.Spacebar)
        }
        assertEquals(listOf("Enter", "Escape", "ArrowDown", "Home", " "), seen.chords.map { it.key })
    }

    @Test
    fun letterWithCtrlIsReportedAsLetterAndMatchesShortcut() = runComposeUiTest {
        val seen = Seen()
        capture(seen)
        onNodeWithTag("t").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.B) } }
        val chord = seen.chords.last { it.key.isNotEmpty() && it.key != "Control" && it.ctrl }
        assertEquals(KeyChord("b", ctrl = true), chord.copy(key = chord.key.lowercase()))
        assertTrue(matchesShortcut(chord, "mod+b", isApple = false))
        assertFalse(matchesShortcut(chord, "mod+b", isApple = true))
    }

    @Test
    fun modifiersAreReportedSeparately() = runComposeUiTest {
        val seen = Seen()
        capture(seen)
        onNodeWithTag("t").performKeyInput {
            withKeyDown(Key.ShiftLeft) { withKeyDown(Key.AltLeft) { pressKey(Key.Z) } }
        }
        val z = seen.chords.last { it.key.lowercase() == "z" }
        assertTrue(z.shift)
        assertTrue(z.alt)
        assertFalse(z.ctrl)
        assertFalse(z.meta)
    }

    @Test
    fun classifiesModifierAndPressKeys() = runComposeUiTest {
        val seen = Seen()
        capture(seen)
        onNodeWithTag("t").performKeyInput {
            pressKey(Key.ShiftLeft)
            pressKey(Key.Enter)
            pressKey(Key.Spacebar)
            pressKey(Key.A)
        }
        val downs = seen.events.filter { it.isKeyDown }
        assertEquals(listOf(true, false, false, false), downs.map { it.isModifierKey })
        assertEquals(listOf(false, true, true, false), downs.map { it.isPressKey })
        assertEquals(downs.size, seen.events.count { it.isKeyUp })
    }

    @Test
    fun primaryModifierFollowsPlatform() = runComposeUiTest {
        val seen = Seen()
        capture(seen)
        onNodeWithTag("t").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        val a = seen.events.last { it.isKeyDown && it.toKeyChord().ctrl && it.toKeyChord().key.lowercase() == "a" }
        assertTrue(a.isPrimaryModifier(isApple = false))
        assertFalse(a.isPrimaryModifier(isApple = true))
        assertEquals(ChangeSource.Keyboard, a.toChangeSource())
    }

    @Test
    fun pointerTypesMapToKindsAndSources() {
        assertEquals(PointerKind.Mouse, PointerType.Mouse.toPointerKind())
        assertEquals(PointerKind.Touch, PointerType.Touch.toPointerKind())
        assertEquals(PointerKind.Pen, PointerType.Stylus.toPointerKind())
        assertEquals(PointerKind.Pen, PointerType.Eraser.toPointerKind())
        assertEquals(PointerKind.Mouse, PointerType.Unknown.toPointerKind())
        assertEquals(ChangeSource.Mouse, PointerType.Mouse.toChangeSource())
        assertEquals(ChangeSource.Touch, PointerType.Touch.toChangeSource())
        assertEquals(ChangeSource.Pen, PointerType.Stylus.toChangeSource())
    }

    private fun synthetic(
        key: Key,
        char: Char? = null,
        shift: Boolean = false,
        ctrl: Boolean = false,
        alt: Boolean = false,
        meta: Boolean = false,
    ): KeyEvent = testKeyDown(key, codePoint = char?.code ?: 0, shift = shift, ctrl = ctrl, alt = alt, meta = meta)

    @Test
    fun reportedCodePointWinsOverTheKeyFallback() {
        assertEquals('x'.code, synthetic(Key.A, 'x').typedCodePoint)
        assertEquals('A'.code, synthetic(Key.A, 'A').typedCodePoint)
    }

    @Test
    fun lettersWithoutACodePointAreDerivedFromTheKey() {
        assertEquals('a'.code, synthetic(Key.A).typedCodePoint)
        assertEquals('z'.code, synthetic(Key.Z).typedCodePoint)
        assertEquals('A'.code, synthetic(Key.A, shift = true).typedCodePoint)
    }

    @Test
    fun digitsSpaceAndPunctuationFallBackToTheUsLayout() {
        assertEquals('0'.code, synthetic(Key.Zero).typedCodePoint)
        assertEquals('7'.code, synthetic(Key.Seven).typedCodePoint)
        assertEquals('7'.code, synthetic(Key.NumPad7).typedCodePoint)
        assertEquals('&'.code, synthetic(Key.Seven, shift = true).typedCodePoint)
        assertEquals(' '.code, synthetic(Key.Spacebar).typedCodePoint)
        assertEquals('-'.code, synthetic(Key.Minus).typedCodePoint)
        assertEquals('_'.code, synthetic(Key.Minus, shift = true).typedCodePoint)
        assertEquals('.'.code, synthetic(Key.Period).typedCodePoint)
        assertEquals('?'.code, synthetic(Key.Slash, shift = true).typedCodePoint)
        assertEquals('/'.code, synthetic(Key.Slash).typedCodePoint)
    }

    @Test
    fun nonPrintableKeysNeverYieldACharacter() {
        listOf(
            Key.Enter, Key.Escape, Key.Tab, Key.Backspace, Key.DirectionDown, Key.MoveHome, Key.F1,
            Key.ShiftLeft, Key.CtrlLeft, Key.AltLeft, Key.MetaLeft, Key.CapsLock,
        ).forEach { assertEquals(0, synthetic(it).typedCodePoint, "$it") }
    }

    @Test
    fun shortcutModifiersSuppressTheFallbackButNotSpaceNormalization() {
        assertEquals(0, synthetic(Key.A, ctrl = true).typedCodePoint)
        assertEquals(0, synthetic(Key.A, meta = true).typedCodePoint)
        assertEquals(0, synthetic(Key.A, alt = true).typedCodePoint)
        assertEquals(0, synthetic(Key.Five, ctrl = true, shift = true).typedCodePoint)
        assertEquals(' '.code, synthetic(Key.Spacebar, ctrl = true).typedCodePoint)
    }
}
