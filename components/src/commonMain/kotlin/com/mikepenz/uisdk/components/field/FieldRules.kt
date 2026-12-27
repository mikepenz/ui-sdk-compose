package com.mikepenz.uisdk.components.field

/**
 * Ready-made rules for `Field(validate = ...)`, standing in for the browser's `type`, `pattern`, `min`, `max`,
 * `minlength` and `maxlength` checks. Each returns `message` when a value breaks it and `null` otherwise.
 *
 * As in the browser an empty value passes: mark the control `required` to refuse it. Text rules check every text the
 * field holds and number rules every number. Combine rules with [all].
 */
public object FieldRules {
    /** The first error of [rules], in their order. */
    public fun all(vararg rules: (FieldValue) -> String?): (FieldValue) -> String? =
        { value -> rules.firstNotNullOfOrNull { it(value) } }

    /** `type="email"`: an address as HTML defines it. */
    public fun email(message: String): (FieldValue) -> String? = pattern(EMAIL, message)

    /** `type="url"`: an absolute URL, a scheme followed by something without whitespace. */
    public fun url(message: String): (FieldValue) -> String? = pattern(URL, message)

    /** `pattern`: [regex] must match the whole text. */
    public fun pattern(regex: Regex, message: String): (FieldValue) -> String? = text(message) { regex.matches(it) }

    /** `minlength`: at least [length] characters. */
    public fun minLength(length: Int, message: String): (FieldValue) -> String? = text(message) { it.length >= length }

    /** `maxlength`: at most [length] characters. It does not stop typing; `InputTransformation.maxLength` does. */
    public fun maxLength(length: Int, message: String): (FieldValue) -> String? = text(message) { it.length <= length }

    /** `min`: no number below [min]. Date and time fields take their own `min`. */
    public fun min(min: Double, message: String): (FieldValue) -> String? =
        { value -> message.takeIf { value.numbers.any { it < min } } }

    /** `max`: no number above [max]. Date and time fields take their own `max`. */
    public fun max(max: Double, message: String): (FieldValue) -> String? =
        { value -> message.takeIf { value.numbers.any { it > max } } }

    private fun text(message: String, valid: (String) -> Boolean): (FieldValue) -> String? =
        { value -> message.takeIf { value.texts.any { it.isNotEmpty() && !valid(it) } } }

    private val EMAIL = Regex(
        "[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?" +
            "(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*",
    )
    private val URL = Regex("[a-zA-Z][a-zA-Z0-9+.-]*:\\S+")
}
