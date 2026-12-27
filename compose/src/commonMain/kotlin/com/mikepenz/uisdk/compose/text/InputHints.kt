package com.mikepenz.uisdk.compose.text

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.mikepenz.uisdk.core.text.EnterKeyHint
import com.mikepenz.uisdk.core.text.InputHintKind
import com.mikepenz.uisdk.core.text.inputHints

/**
 * The keyboard a field of this kind asks for (ui-sdk `inputHints`): its type, capitalization, autocorrect and the Enter
 * key's [enter] action. Pass it to a text field's `keyboardOptions`.
 */
public fun InputHintKind.keyboardOptions(enter: EnterKeyHint? = null): KeyboardOptions {
    val hints = inputHints(this, enter)
    return KeyboardOptions(
        capitalization = when (hints.autoCapitalize) {
            "off", "none" -> KeyboardCapitalization.None
            "words" -> KeyboardCapitalization.Words
            "characters" -> KeyboardCapitalization.Characters
            "sentences", "on" -> KeyboardCapitalization.Sentences
            else -> KeyboardCapitalization.Unspecified
        },
        autoCorrectEnabled = hints.autoCorrect,
        keyboardType = when (this) {
            InputHintKind.Email -> KeyboardType.Email
            InputHintKind.Url -> KeyboardType.Uri
            InputHintKind.Tel -> KeyboardType.Phone
            InputHintKind.OneTimeCode, InputHintKind.Numeric -> KeyboardType.Number
            InputHintKind.Decimal -> KeyboardType.Decimal
            InputHintKind.CurrentPassword, InputHintKind.NewPassword -> KeyboardType.Password
            else -> KeyboardType.Text
        },
        imeAction = when (hints.enterKeyHint) {
            EnterKeyHint.Enter -> ImeAction.None
            EnterKeyHint.Done -> ImeAction.Done
            EnterKeyHint.Go -> ImeAction.Go
            EnterKeyHint.Next -> ImeAction.Next
            EnterKeyHint.Previous -> ImeAction.Previous
            EnterKeyHint.Search -> ImeAction.Search
            EnterKeyHint.Send -> ImeAction.Send
            null -> ImeAction.Unspecified
        },
    )
}

/** What the platform's autofill may put into a field of this kind, or `null` when autofill has nothing to offer. */
public val InputHintKind.contentType: ContentType?
    get() = when (this) {
        InputHintKind.Email -> ContentType.EmailAddress
        InputHintKind.Tel -> ContentType.PhoneNumber
        InputHintKind.OneTimeCode -> ContentType.SmsOtpCode
        InputHintKind.Name -> ContentType.PersonFullName
        InputHintKind.Username -> ContentType.Username
        InputHintKind.CurrentPassword -> ContentType.Password
        InputHintKind.NewPassword -> ContentType.NewPassword
        InputHintKind.PostalCode -> ContentType.PostalCode
        InputHintKind.Search,
        InputHintKind.Url,
        InputHintKind.Numeric,
        InputHintKind.Decimal,
        InputHintKind.Message,
        -> null
    }

/** Tells autofill what kind of field this is. Put it on the text field. */
public fun Modifier.inputHints(kind: InputHintKind): Modifier {
    val type = kind.contentType ?: return this
    return semantics { contentType = type }
}
