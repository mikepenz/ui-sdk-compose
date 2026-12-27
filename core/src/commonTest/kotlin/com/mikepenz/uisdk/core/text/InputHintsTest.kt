package com.mikepenz.uisdk.core.text

import kotlin.test.Test
import kotlin.test.assertEquals

class InputHintsTest {
    @Test
    fun emailStaysExactlyAsTyped() {
        assertEquals(
            InputHints("email", EnterKeyHint.Next, "email", "none", autoCorrect = false, spellCheck = false),
            inputHints(InputHintKind.Email, enter = EnterKeyHint.Next),
        )
    }

    @Test
    fun aMessageGetsCorrectionsAndASendKey() {
        assertEquals(
            InputHints(null, EnterKeyHint.Send, "off", "sentences", autoCorrect = true, spellCheck = true),
            inputHints(InputHintKind.Message),
        )
    }

    @Test
    fun thereAreThirteenKinds() {
        assertEquals(13, InputHintKind.entries.size)
    }
}
