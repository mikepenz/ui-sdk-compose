package com.mikepenz.uisdk.core.number

/**
 * Exact decimal view of a [Double]'s shortest round-trip representation (what `Intl.NumberFormat` rounds).
 * `value = (negative ? -1 : 1) * digits * 10^exp`; [digits] has no leading and no trailing zeros ("0" for zero).
 */
internal class Decimal(val negative: Boolean, val digits: String, val exp: Int) {
    val isZero: Boolean get() = digits == "0"

    /** Number of digits before the decimal point (0 for values below one). */
    val integerLength: Int get() = if (isZero) 0 else maxOf(0, digits.length + exp)

    /** Decimals needed to write this number exactly. */
    val decimals: Int get() = maxOf(0, -exp)

    fun shifted(by: Int): Decimal = if (isZero) this else Decimal(negative, digits, exp + by)

    fun toDouble(): Double {
        val text = if (isZero) "0" else "${if (negative) "-" else ""}${digits}e$exp"
        return text.toDouble()
    }

    /** Integer part digits (without sign), "0" when below one. */
    fun integerPart(): String = when {
        isZero -> "0"
        exp >= 0 -> digits + "0".repeat(exp)
        -exp >= digits.length -> "0"
        else -> digits.substring(0, digits.length + exp)
    }

    /** Fraction digits (no point), possibly empty. */
    fun fractionPart(): String = when {
        isZero || exp >= 0 -> ""
        -exp >= digits.length -> "0".repeat(-exp - digits.length) + digits
        else -> digits.substring(digits.length + exp)
    }

    /** Rounds half away from zero so that no digit below `10^-fractionDigits` remains. */
    fun roundedTo(fractionDigits: Int): Decimal {
        val target = -fractionDigits
        if (isZero || exp >= target) return this
        val cut = target - exp
        val keep = digits.length - cut
        if (keep < 0) return Decimal(negative, "0", 0)
        val kept = digits.substring(0, keep)
        val up = digits[keep] >= '5'
        val result = if (up) incrementDigits(kept) else kept
        return normalized(negative, result, target)
    }

    companion object {
        fun of(value: Double): Decimal {
            val negative = value < 0
            var text = kotlin.math.abs(value).toString().lowercase()
            var exponent = 0
            val e = text.indexOf('e')
            if (e >= 0) {
                exponent = text.substring(e + 1).removePrefix("+").toInt()
                text = text.substring(0, e)
            }
            val dot = text.indexOf('.')
            val raw = if (dot >= 0) text.removeRange(dot, dot + 1) else text
            val fraction = if (dot >= 0) text.length - dot - 1 else 0
            return normalized(negative, raw, exponent - fraction)
        }

        fun normalized(negative: Boolean, digits: String, exp: Int): Decimal {
            val trimmedLead = digits.trimStart('0')
            if (trimmedLead.isEmpty()) return Decimal(false, "0", 0)
            val trimmed = trimmedLead.trimEnd('0')
            return Decimal(negative, trimmed, exp + (trimmedLead.length - trimmed.length))
        }

        private fun incrementDigits(digits: String): String {
            if (digits.isEmpty()) return "1"
            val chars = digits.toCharArray()
            var i = chars.size - 1
            while (i >= 0) {
                if (chars[i] == '9') {
                    chars[i] = '0'
                    i--
                } else {
                    chars[i] = chars[i] + 1
                    return chars.concatToString()
                }
            }
            return "1" + chars.concatToString()
        }
    }
}
