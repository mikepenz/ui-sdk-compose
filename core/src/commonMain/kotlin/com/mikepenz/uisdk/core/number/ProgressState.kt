package com.mikepenz.uisdk.core.number

/** Status of a [ProgressState]. */
public enum class ProgressStatus { Unknown, Progressing, Complete }

/**
 * Progress/Meter value model (`progressbar` role). A `null` [value] is indeterminate. The value is clamped to
 * `[min, max]`.
 */
public data class ProgressState(val value: Double?, val min: Double = 0.0, val max: Double = 100.0) {
    init {
        require(max > min) { "max must be greater than min" }
    }

    /** The value clamped into the range, `null` when indeterminate. */
    public val clampedValue: Double? get() = value?.takeIf { it.isFinite() }?.let { clamp(it, min, max) }

    /** 0..100, `null` when indeterminate. */
    public val percent: Double? get() = clampedValue?.let { (it - min) / (max - min) * 100.0 }

    /** `Unknown` when indeterminate, `Complete` at max, else `Progressing`. */
    public val status: ProgressStatus
        get() {
            val v = clampedValue ?: return ProgressStatus.Unknown
            return if (v >= max) ProgressStatus.Complete else ProgressStatus.Progressing
        }

    /** Text for `aria-valuetext`: the percentage (`"40%"`) or empty when indeterminate. */
    public fun valueText(symbols: NumberSymbols = NumberSymbols.Default): String =
        percent?.let { formatNumber(it / 100.0, symbols, NumberFormatOptions(style = NumberStyle.Percent)) } ?: ""
}
