package com.mikepenz.uisdk.core.text

/** What a field holds (ui-sdk `InputHintKind`). */
public enum class InputHintKind(
    /** The ui-sdk name, like `one-time-code`. */
    public val id: String,
) {
    Search("search"),
    Email("email"),
    Tel("tel"),
    Url("url"),
    OneTimeCode("one-time-code"),
    Numeric("numeric"),
    Decimal("decimal"),
    Name("name"),
    Username("username"),
    CurrentPassword("current-password"),
    NewPassword("new-password"),
    PostalCode("postal-code"),
    Message("message"),
}

/** What the Return key says (ui-sdk `EnterKeyHint`). */
public enum class EnterKeyHint { Enter, Done, Go, Next, Previous, Search, Send }

/**
 * The hints of one kind of field, spelled as the HTML attributes ui-sdk returns. `null` leaves the choice to the
 * platform. `:ui-sdk-compose` turns a kind into `KeyboardOptions` and a `ContentType`.
 */
public data class InputHints(
    val inputMode: String? = null,
    val enterKeyHint: EnterKeyHint? = null,
    val autoComplete: String? = null,
    val autoCapitalize: String? = null,
    val autoCorrect: Boolean? = null,
    val spellCheck: Boolean? = null,
)

/** The hints for a field of [kind] (ui-sdk `inputHints`); [enter] replaces what the kind says the Return key does. */
public fun inputHints(kind: InputHintKind, enter: EnterKeyHint? = null): InputHints {
    fun address(mode: String?, complete: String) =
        InputHints(inputMode = mode, autoComplete = complete, autoCapitalize = "none", autoCorrect = false, spellCheck = false)

    val hints = when (kind) {
        InputHintKind.Search ->
            InputHints(inputMode = "search", enterKeyHint = EnterKeyHint.Search, autoComplete = "off", autoCapitalize = "none", spellCheck = false)
        InputHintKind.Email -> address("email", "email")
        InputHintKind.Tel -> InputHints(inputMode = "tel", autoComplete = "tel")
        InputHintKind.Url -> address("url", "url")
        InputHintKind.OneTimeCode -> address("numeric", "one-time-code")
        InputHintKind.Numeric -> InputHints(inputMode = "numeric", autoComplete = "off")
        InputHintKind.Decimal -> InputHints(inputMode = "decimal", autoComplete = "off")
        InputHintKind.Name -> address(null, "name").copy(autoCapitalize = "words")
        InputHintKind.Username -> address(null, "username")
        InputHintKind.CurrentPassword -> address(null, "current-password")
        InputHintKind.NewPassword -> address(null, "new-password")
        InputHintKind.PostalCode -> address(null, "postal-code").copy(autoCapitalize = "characters")
        InputHintKind.Message ->
            InputHints(enterKeyHint = EnterKeyHint.Send, autoComplete = "off", autoCapitalize = "sentences", autoCorrect = true, spellCheck = true)
    }
    return if (enter != null) hints.copy(enterKeyHint = enter) else hints
}
