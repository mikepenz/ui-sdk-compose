package com.mikepenz.uisdk.compose.platform

import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.mikepenz.uisdk.compose.text.contentType
import com.mikepenz.uisdk.compose.text.keyboardOptions
import com.mikepenz.uisdk.core.text.EnterKeyHint
import com.mikepenz.uisdk.core.text.InputHintKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InputHintsTest {
    @Test
    fun kindsMapToKeyboardsAndAutofill() {
        val email = InputHintKind.Email.keyboardOptions(EnterKeyHint.Send)
        assertEquals(KeyboardType.Email, email.keyboardType)
        assertEquals(ImeAction.Send, email.imeAction)
        assertEquals(false, email.autoCorrectEnabled)
        assertEquals(ContentType.SmsOtpCode, InputHintKind.OneTimeCode.contentType)
        assertNull(InputHintKind.Search.contentType)
        InputHintKind.entries.forEach { it.keyboardOptions() }
    }
}
