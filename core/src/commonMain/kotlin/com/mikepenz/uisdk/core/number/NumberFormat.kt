package com.mikepenz.uisdk.core.number

/** Locale-neutral symbols used to write and read numbers. */
public data class NumberSymbols(
    val decimal: String = ".",
    val group: String = ",",
    val minus: String = "-",
    val plus: String = "+",
    val percent: String = "%",
    /** Suffixes for thousand, million, billion, trillion when [NumberFormatOptions.compact] is on. */
    val compact: List<String> = listOf("K", "M", "B", "T"),
) {
    public companion object {
        /** `1,234.5` */
        public val Default: NumberSymbols = NumberSymbols()

        /** `1.234,5` (German, Spanish, Italian, ...). */
        public val CommaDecimal: NumberSymbols = NumberSymbols(decimal = ",", group = ".")

        /** `1 234,5` with a narrow no-break space (French, Russian, ...). */
        public val SpaceGrouped: NumberSymbols = NumberSymbols(decimal = ",", group = "\u202F")
    }
}

/** Overall style of a formatted number. */
public enum class NumberStyle { Decimal, Percent, Currency, Unit }

/** When to write a sign (`Intl` `signDisplay`). */
public enum class SignDisplay { Auto, Always, ExceptZero, Never }

/**
 * Formatting options (the locale-neutral subset of `Intl.NumberFormat` options).
 *
 * @property currency currency text (`"$"`, `"EUR"`) for [NumberStyle.Currency], written before the number unless
 *   [currencyAfter] (then separated by a no-break space).
 * @property unit unit text for [NumberStyle.Unit] (`"km"`), written after the number separated by [unitSeparator].
 * @property minimumFractionDigits `null` = 2 for currency, else 0.
 * @property maximumFractionDigits `null` = 2 for currency, 0 for percent, 3 otherwise (compact: derived from magnitude).
 */
public data class NumberFormatOptions(
    val style: NumberStyle = NumberStyle.Decimal,
    val currency: String = "",
    val currencyAfter: Boolean = false,
    val unit: String = "",
    val unitSeparator: String = " ",
    val minimumIntegerDigits: Int = 1,
    val minimumFractionDigits: Int? = null,
    val maximumFractionDigits: Int? = null,
    val useGrouping: Boolean = true,
    val signDisplay: SignDisplay = SignDisplay.Auto,
    val compact: Boolean = false,
) {
    init {
        require(minimumIntegerDigits >= 1) { "minimumIntegerDigits must be >= 1" }
    }

    internal fun resolvedMinFraction(): Int = minimumFractionDigits ?: if (style == NumberStyle.Currency) 2 else 0

    internal fun resolvedMaxFraction(): Int? {
        val min = resolvedMinFraction()
        val max = maximumFractionDigits ?: when {
            compact -> null
            style == NumberStyle.Currency -> 2
            style == NumberStyle.Percent -> 0
            else -> 3
        }
        return max?.let { maxOf(it, min) }
    }
}

/** Kind of a [NumberPart]. */
public enum class NumberPartType { Integer, Group, Decimal, Fraction, MinusSign, PlusSign, Currency, PercentSign, Unit, Compact, Literal }

/** One piece of a formatted number, for styling digits separately or animating them. */
public data class NumberPart(val type: NumberPartType, val value: String)

/** Formats to typed parts. `null`, NaN and infinities give an empty list. */
public fun formatNumberToParts(
    value: Double?,
    symbols: NumberSymbols = NumberSymbols.Default,
    options: NumberFormatOptions = NumberFormatOptions(),
): List<NumberPart> {
    if (value == null || !value.isFinite()) return emptyList()
    var dec = Decimal.of(value)
    if (options.style == NumberStyle.Percent) dec = dec.shifted(2)
    var compactIndex = -1
    val minFraction = options.resolvedMinFraction()
    if (options.compact) {
        val scaled = compactScale(dec, symbols)
        dec = scaled.first
        compactIndex = scaled.second
        dec = dec.roundedTo(options.resolvedMaxFraction() ?: maxOf(0, 2 - dec.integerLength).coerceAtLeast(minFraction))
        if (compactIndex < symbols.compact.size - 1 && dec.integerLength > 3) {
            dec = dec.shifted(-3)
            compactIndex++
            dec = dec.roundedTo(maxOf(0, 2 - dec.integerLength).coerceAtLeast(minFraction))
        }
    } else {
        dec = dec.roundedTo(options.resolvedMaxFraction() ?: 0)
    }
    val negative = value < 0 || (value == 0.0 && 1.0 / value < 0)
    var integer = dec.integerPart()
    var fraction = dec.fractionPart().trimEnd('0')
    if (fraction.length < minFraction) fraction = fraction.padEnd(minFraction, '0')
    if (integer.length < options.minimumIntegerDigits) integer = integer.padStart(options.minimumIntegerDigits, '0')

    val parts = ArrayList<NumberPart>()
    val sign = signFor(negative, dec.isZero, options.signDisplay)
    when (sign) {
        '-' -> parts += NumberPart(NumberPartType.MinusSign, symbols.minus)
        '+' -> parts += NumberPart(NumberPartType.PlusSign, symbols.plus)
        else -> Unit
    }
    if (options.style == NumberStyle.Currency && !options.currencyAfter) {
        parts += NumberPart(NumberPartType.Currency, options.currency)
    }
    parts += integerParts(integer, symbols, options.useGrouping)
    if (fraction.isNotEmpty()) {
        parts += NumberPart(NumberPartType.Decimal, symbols.decimal)
        parts += NumberPart(NumberPartType.Fraction, fraction)
    }
    if (compactIndex >= 0 && compactIndex < symbols.compact.size) {
        parts += NumberPart(NumberPartType.Compact, symbols.compact[compactIndex])
    }
    when (options.style) {
        NumberStyle.Percent -> parts += NumberPart(NumberPartType.PercentSign, symbols.percent)
        NumberStyle.Currency -> if (options.currencyAfter) {
            parts += NumberPart(NumberPartType.Literal, "\u00A0")
            parts += NumberPart(NumberPartType.Currency, options.currency)
        }
        NumberStyle.Unit -> {
            if (options.unitSeparator.isNotEmpty()) parts += NumberPart(NumberPartType.Literal, options.unitSeparator)
            parts += NumberPart(NumberPartType.Unit, options.unit)
        }
        NumberStyle.Decimal -> Unit
    }
    return parts
}

private fun signFor(negative: Boolean, zero: Boolean, display: SignDisplay): Char? = when (display) {
    SignDisplay.Never -> null
    SignDisplay.Auto -> if (negative) '-' else null
    SignDisplay.Always -> if (negative) '-' else '+'
    SignDisplay.ExceptZero -> if (zero) null else if (negative) '-' else '+'
}

private fun integerParts(integer: String, symbols: NumberSymbols, grouping: Boolean): List<NumberPart> {
    if (!grouping || integer.length <= 3) return listOf(NumberPart(NumberPartType.Integer, integer))
    val out = ArrayList<NumberPart>()
    val first = integer.length % 3
    var index = 0
    if (first > 0) {
        out += NumberPart(NumberPartType.Integer, integer.substring(0, first))
        index = first
    }
    while (index < integer.length) {
        if (out.isNotEmpty()) out += NumberPart(NumberPartType.Group, symbols.group)
        out += NumberPart(NumberPartType.Integer, integer.substring(index, index + 3))
        index += 3
    }
    return out
}

/** Picks the compact magnitude: returns the scaled decimal and the suffix index (-1 = none). */
private fun compactScale(dec: Decimal, symbols: NumberSymbols): Pair<Decimal, Int> {
    var index = -1
    var scaled = dec
    while (index < symbols.compact.size - 1 && scaled.integerLength > 3) {
        scaled = scaled.shifted(-3)
        index++
    }
    return scaled to index
}

/** Formats [value] (see [formatNumberToParts]); `null` and non-finite values give empty text. */
public fun formatNumber(
    value: Double?,
    symbols: NumberSymbols = NumberSymbols.Default,
    options: NumberFormatOptions = NumberFormatOptions(),
): String = formatNumberToParts(value, symbols, options).joinToString("") { it.value }

/** Formats [value] with a custom function; `null` and non-finite values give empty text without calling [format]. */
public fun formatNumber(value: Double?, format: (Double) -> String): String =
    if (value == null || !value.isFinite()) "" else format(value)

/**
 * Formats a range, writing shared suffixes once: `3–5%`, `3–5 km`; prefixes (currency) are kept on both ends:
 * `$3 – $5`. Equal endpoints give `~3`. Empty when either end is empty.
 */
public fun formatNumberRange(
    start: Double?,
    end: Double?,
    symbols: NumberSymbols = NumberSymbols.Default,
    options: NumberFormatOptions = NumberFormatOptions(),
): String {
    val a = formatNumberToParts(start, symbols, options)
    val b = formatNumberToParts(end, symbols, options)
    if (a.isEmpty() || b.isEmpty()) return ""
    val textA = a.joinToString("") { it.value }
    val textB = b.joinToString("") { it.value }
    if (textA == textB) return "~$textA"
    fun suffixLength(parts: List<NumberPart>): Int {
        var n = 0
        for (p in parts.asReversed()) {
            val isNumberPart = p.type in setOf(NumberPartType.Integer, NumberPartType.Fraction, NumberPartType.Decimal, NumberPartType.Group, NumberPartType.Compact)
            if (isNumberPart) {
                break
            }
            n++
        }
        return n
    }
    val sa = suffixLength(a)
    val sb = suffixLength(b)
    val hasPrefix = a.first().type != NumberPartType.Integer
    if (sa == sb && sa > 0 && a.takeLast(sa) == b.takeLast(sb) && !hasPrefix) {
        val shared = a.takeLast(sa).joinToString("") { it.value }
        return textA.removeSuffix(shared) + "\u2013" + textB
    }
    return if (hasPrefix) "$textA \u2013 $textB" else "$textA\u2013$textB"
}
