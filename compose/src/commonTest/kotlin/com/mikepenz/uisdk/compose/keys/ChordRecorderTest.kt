package com.mikepenz.uisdk.compose.keys

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.IgnoreWhereLeftAltComposes
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.testKeyDown
import com.mikepenz.uisdk.compose.testKeyUp
import com.mikepenz.uisdk.core.platform.KeyChord
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ChordRecorderTest {
    private lateinit var recorder: ChordRecorder
    private val recorded = mutableListOf<KeyChord>()
    private var canceled = 0

    /** Key-downs an ancestor of the recorder element hears. */
    private val heard = mutableListOf<Key>()
    private var focusable by mutableStateOf(true)
    private var shown by mutableStateOf(true)

    private fun ComposeUiTest.scene(unshiftedKey: Boolean = false) {
        setContent {
            val r = rememberChordRecorder(onRecord = { recorded += it }, onCancel = { canceled++ }, unshiftedKey = unshiftedKey)
            recorder = r
            Column(
                Modifier.onKeyEvent {
                    if (it.type == KeyEventType.KeyDown) heard += it.key
                    false
                },
            ) {
                if (shown) {
                    Box(
                        Modifier.testTag("recorder").size(40.dp).chordRecorder(r)
                            .then(if (focusable) Modifier.press { r.start() } else Modifier),
                    )
                }
                Box(Modifier.testTag("other").size(40.dp).focusable())
            }
        }
    }

    private fun ComposeUiTest.clickRecorder() {
        onNodeWithTag("recorder").performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun aClickStartsItAndTheNextChordIsRecorded() = runComposeUiTest {
        scene()
        clickRecorder()
        assertTrue(recorder.recording)
        press(Key.K, ctrl = true, shift = true)
        assertEquals(listOf(KeyChord(key = "K", ctrl = true, shift = true)), recorded.map { it.copy(key = it.key.uppercase()) })
        assertFalse(recorder.recording)
        assertEquals(emptyList(), heard.filter { it == Key.K })
        press(Key.J)
        assertEquals(1, recorded.size)
        assertTrue(Key.J in heard)
        assertEquals(0, canceled)
    }

    /** Presses [key] as a keyboard that types [char] for it would report it. */
    private fun ComposeUiTest.type(key: Key, char: Char, alt: Boolean = false, ctrl: Boolean = false, shift: Boolean = false) {
        onNodeWithTag("recorder").performKeyPress(testKeyDown(key, codePoint = char.code, shift = shift, ctrl = ctrl, alt = alt, meta = false))
        onNodeWithTag("recorder").performKeyPress(testKeyUp(key))
        waitForIdle()
    }

    /** Runs [block] as on a host where Option composes characters ([composes]), or where Alt composes nothing. */
    private fun withOption(composes: Boolean, block: () -> Unit) {
        val before = optionComposes
        optionComposes = composes
        try {
            block()
        } finally {
            optionComposes = before
        }
    }

    /** Option on a Mac composes: Alt+A types å, and the chord still names the key. */
    @Test
    fun anAltChordNamesTheKeyNotTheCharacterAltComposes() = runComposeUiTest {
        withOption(true) {
            scene()
            clickRecorder()
            type(Key.A, 'å', alt = true)
            clickRecorder()
            type(Key.A, 'Å', alt = true, shift = true)
            clickRecorder()
            // Ctrl+Option on a Mac is no AltGr.
            type(Key.L, '@', alt = true, ctrl = true)
            assertEquals(
                listOf(KeyChord("a", alt = true), KeyChord("a", alt = true, shift = true), KeyChord("l", ctrl = true, alt = true)),
                recorded,
            )
        }
    }

    /** A key no layout names a letter for keeps what it typed: no guess from where the key is. */
    @Test
    @IgnoreWhereLeftAltComposes
    fun anOptionChordOnAPunctuationKeyKeepsItsCharacter() = runComposeUiTest {
        withOption(true) {
            scene()
            clickRecorder()
            type(Key.Comma, '≤', alt = true)
            assertEquals(listOf(KeyChord("≤", alt = true)), recorded)
        }
    }

    /** Without Option (Windows, Linux) a plain character is the key's own, and AltGr types what it types. */
    @Test
    @IgnoreWhereLeftAltComposes
    fun whereAltComposesNothingTheCharacterStays() = runComposeUiTest {
        withOption(false) {
            scene()
            clickRecorder()
            type(Key.Two, 'é', alt = true)
            clickRecorder()
            type(Key.Q, '@', alt = true, ctrl = true)
            assertEquals(listOf(KeyChord("é", alt = true), KeyChord("@", ctrl = true, alt = true)), recorded)
        }
    }

    /** Clicks the recorder and presses [key] with Shift, typing [char]. */
    private fun ComposeUiTest.shifted(key: Key, char: Char, alt: Boolean = false, ctrl: Boolean = false) {
        clickRecorder()
        type(key, char, alt = alt, ctrl = ctrl, shift = true)
    }

    @Test
    fun withUnshiftedKeyAShiftChordNamesTheKeyWithoutWhatShiftComposed() = runComposeUiTest {
        withOption(false) {
            scene(unshiftedKey = true)
            shifted(Key.One, '!')
            shifted(Key.Zero, ')')
            shifted(Key.A, 'A')
            // French: the digit row types its digit with Shift.
            shifted(Key.Two, '2')
            shifted(Key.NumPad7, '7')
            // Ctrl turns the character into a control code.
            shifted(Key.B, 2.toChar(), ctrl = true)
            clickRecorder()
            press(Key.F5, shift = true)
            // Without Shift nothing was composed: the French digit row stays what it types.
            clickRecorder()
            type(Key.One, '&', ctrl = true)
            assertEquals(listOf("1", "0", "a", "2", "7", "b", "F5", "&"), recorded.map { it.key })
            assertEquals(List(7) { true } + false, recorded.map { it.shift })
        }
    }

    @Test
    fun withUnshiftedKeyAnOptionShiftChordStillNamesTheKey() = runComposeUiTest {
        withOption(true) {
            scene(unshiftedKey = true)
            shifted(Key.A, 'Å', alt = true)
            shifted(Key.One, '⁄', alt = true)
            assertEquals(listOf(KeyChord("a", shift = true, alt = true), KeyChord("1", shift = true, alt = true)), recorded)
        }
    }

    /** Android names these from its key map; the other platforms go by what Shift typed. */
    @Test
    @IgnoreWhereLeftAltComposes
    fun withUnshiftedKeyWithoutAKeyMapTheTypedCharacterDecides() = runComposeUiTest {
        scene(unshiftedKey = true)
        // German: a letter on a key that US keyboards use for punctuation.
        shifted(Key.Apostrophe, 'Ä')
        shifted(Key.Comma, '<')
        // French on macOS reports the M key for `,` and `?`: no letter is guessed from it.
        shifted(Key.M, '?')
        shifted(Key.NumPadAdd, '+')
        assertEquals(listOf("ä", "<", "?", "+"), recorded.map { it.key })
    }

    @Test
    fun byDefaultAShiftChordKeepsTheTypedCharacter() = runComposeUiTest {
        withOption(false) {
            scene()
            shifted(Key.One, '!')
            shifted(Key.A, 'A')
            shifted(Key.Comma, '<')
            assertEquals(listOf("!", "A", "<"), recorded.map { it.key })
        }
    }

    @Test
    fun modifiersAloneAreIgnoredAndFunctionKeysRecorded() = runComposeUiTest {
        scene()
        clickRecorder()
        press(Key.ShiftLeft)
        press(Key.CtrlLeft)
        press(Key.MetaLeft)
        press(Key.AltLeft)
        assertTrue(recorder.recording)
        assertEquals(emptyList(), recorded)
        press(Key.F2)
        assertEquals(listOf(KeyChord(key = "F2")), recorded)
    }

    @Test
    fun escapeCancelsAndWithAModifierIsRecorded() = runComposeUiTest {
        scene()
        clickRecorder()
        press(Key.Escape)
        assertFalse(recorder.recording)
        assertEquals(1, canceled)
        assertEquals(emptyList(), recorded)
        assertFalse(Key.Escape in heard)

        clickRecorder()
        press(Key.Escape, shift = true)
        assertEquals(listOf(KeyChord(key = "Escape", shift = true)), recorded)
    }

    @Test
    fun aKeyHeldFromStartingItIsNotTheChord() = runComposeUiTest {
        scene()
        onNodeWithTag("recorder").requestFocus()
        onAllNodes(isRoot()).onFirst().performKeyInput {
            keyDown(Key.Enter)
            advanceEventTime(1_000)
            keyUp(Key.Enter)
        }
        waitForIdle()
        assertTrue(recorder.recording)
        assertEquals(emptyList(), recorded)
        press(Key.Enter)
        assertEquals(listOf(KeyChord(key = "Enter")), recorded)
        assertFalse(recorder.recording, "the release of the recorded Enter does not start it again")
    }

    @Test
    fun aReleaseThatNeverComesIsForgottenWhenCommandIsReleased() = runComposeUiTest {
        scene()
        clickRecorder()
        runOnIdle {
            // What macOS sends for Command+K: no release of K.
            assertTrue(recorder.handle(testKeyDown(Key.K, meta = true)))
            recorder.handle(testKeyUp(Key.MetaLeft))
            recorder.start()
            assertTrue(recorder.handle(testKeyDown(Key.K)))
        }
        assertEquals(2, recorded.size)
    }

    @Test
    fun losingFocusCancelsAndStopSaysNothing() = runComposeUiTest {
        scene()
        clickRecorder()
        onNodeWithTag("other").requestFocus()
        waitForIdle()
        assertFalse(recorder.recording)
        assertEquals(1, canceled)

        clickRecorder()
        runOnIdle { recorder.stop() }
        assertFalse(recorder.recording)
        assertEquals(1, canceled)
    }

    @Test
    fun aRecorderThatCannotTakeTheKeysOrLeavesDoesNotStayOn() = runComposeUiTest {
        scene()
        focusable = false
        waitForIdle()
        runOnIdle { recorder.start() }
        waitForIdle()
        assertFalse(recorder.recording)
        assertEquals(1, canceled)

        focusable = true
        waitForIdle()
        clickRecorder()
        shown = false
        waitForIdle()
        assertFalse(recorder.recording)
        onNodeWithTag("other").requestFocus()
        press(Key.A)
        assertEquals(emptyList(), recorded)
    }

    @Test
    fun escapeInADialogEndsTheRecordingAndKeepsTheDialog() = runComposeUiTest {
        var open = true
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(dialogPreset, defaultOpen = true, onOpenChange = { o, _ -> open = o })
                PopupContent(popup) {
                    val r = rememberChordRecorder(onRecord = { recorded += it }, onCancel = { canceled++ })
                    recorder = r
                    Box(Modifier.testTag("recorder").size(40.dp).chordRecorder(r).press { r.start() })
                }
            }
        }
        clickRecorder()
        press(Key.Escape)
        assertEquals(1, canceled)
        assertTrue(open)
        press(Key.Escape)
        assertFalse(open)
    }
}
