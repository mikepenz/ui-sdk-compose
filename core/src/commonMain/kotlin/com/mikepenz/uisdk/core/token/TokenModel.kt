package com.mikepenz.uisdk.core.token

/** Load state of a [Token]. */
public enum class TokenStatus {
    /** Still loading (e.g. a resolving mention). */
    Pending,

    /** Needs the user (e.g. an ambiguous mention). */
    Unresolved,
}

/**
 * An inline token (chip) in the editor.
 *
 * @property type kind such as `mention`, `file`, `skill`.
 * @property value the id your app uses.
 * @property label text shown on the chip and announced by screen readers.
 * @property key stable identity; the editor generates one when blank.
 * @property data render-only data (icon, run state); never serialized.
 */
public data class Token(
    val type: String,
    val value: String,
    val label: String,
    val key: String = "",
    val status: TokenStatus? = null,
    val data: Any? = null,
)

/** One element of a [TokenInputValue]: a run of plain text or a token. */
public sealed interface TokenInputItem {
    /** Plain text. */
    public data class Text(val text: String) : TokenInputItem

    /** A token. */
    public data class Chip(val token: Token) : TokenInputItem
}

/** The value of a Token Input: plain text and tokens in order. */
public typealias TokenInputValue = List<TokenInputItem>

/**
 * Reads and writes token values as text (ui-sdk `TokenCodec`).
 *
 * @property format writes a token as text.
 * @property parse converts text back into a value, with tokens wherever their text appears.
 * @property escape writes plain text so [parse] reads it back as plain text; `next` is the token that follows, if any.
 */
public class TokenCodec(
    public val format: (Token) -> String,
    public val parse: (String) -> TokenInputValue,
    public val escape: (text: String, next: Token?) -> String = { text, _ -> text },
) {
    public companion object {
        private fun isTypeChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c == '-'

        /** The default `[@label](type:value)` syntax; token types may use letters, digits, `_` and `-`. */
        public val Default: TokenCodec = TokenCodec(
            format = { "[@${it.label}](${it.type}:${it.value})" },
            parse = ::parseDefault,
        )

        private fun parseDefault(text: String): TokenInputValue {
            val out = ArrayList<TokenInputItem>()
            val plain = StringBuilder()
            var i = 0
            fun flush() {
                if (plain.isNotEmpty()) {
                    out += TokenInputItem.Text(plain.toString())
                    plain.clear()
                }
            }
            while (i < text.length) {
                if (text.startsWith("[@", i)) {
                    val closeLabel = text.indexOf("](", i + 2)
                    val closeValue = if (closeLabel >= 0) text.indexOf(')', closeLabel + 2) else -1
                    if (closeLabel >= 0 && closeValue >= 0) {
                        val label = text.substring(i + 2, closeLabel)
                        val body = text.substring(closeLabel + 2, closeValue)
                        val colon = body.indexOf(':')
                        val type = if (colon > 0) body.substring(0, colon) else ""
                        if (!label.contains(']') && type.isNotEmpty() && type.all(::isTypeChar)) {
                            flush()
                            out += TokenInputItem.Chip(Token(type, body.substring(colon + 1), label))
                            i = closeValue + 1
                            continue
                        }
                    }
                }
                plain.append(text[i])
                i++
            }
            flush()
            return out
        }
    }
}

/** Writes [value] as text with [codec] (default `[@label](type:value)`), escaping plain text before tokens. */
public fun toText(value: TokenInputValue, codec: TokenCodec = TokenCodec.Default): String {
    val sb = StringBuilder()
    for ((i, item) in value.withIndex()) {
        when (item) {
            is TokenInputItem.Text -> sb.append(codec.escape(item.text, (value.getOrNull(i + 1) as? TokenInputItem.Chip)?.token))
            is TokenInputItem.Chip -> sb.append(codec.format(item.token))
        }
    }
    return sb.toString()
}

/** Reads codec text into a value (tokens where their text appears). */
public fun fromText(text: String, codec: TokenCodec = TokenCodec.Default): TokenInputValue = codec.parse(text)

/** Writes [value] as people read it: plain text plus each token's label. */
public fun toLabel(value: TokenInputValue): String = value.joinToString("") {
    when (it) {
        is TokenInputItem.Text -> it.text
        is TokenInputItem.Chip -> it.token.label
    }
}
