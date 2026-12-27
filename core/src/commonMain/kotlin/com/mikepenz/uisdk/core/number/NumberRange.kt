package com.mikepenz.uisdk.core.number

/** Snap points for [scrubTo]: values within [threshold] of one of [points] are pulled onto it. */
public data class SnapPoints(val points: List<Double>, val threshold: Double) {
    init {
        require(threshold >= 0.0) { "threshold must be >= 0" }
    }
}

/**
 * A numeric range with a step grid (ui-sdk `{ min, max, step, largeStep?, smallStep?, snap? }`).
 *
 * The grid starts at [min] when it is finite (like a native range input). A [step] of `0` means no grid: values stay
 * inside the bounds but are not rounded.
 *
 * @property largeStep used by Shift and Page keys; `null` means 10 steps.
 * @property smallStep used by Alt; `null` means 1 step.
 */
public data class NumberRange(
    val min: Double,
    val max: Double,
    val step: Double = 1.0,
    val largeStep: Double? = null,
    val smallStep: Double? = null,
    val snap: SnapPoints? = null,
) {
    init {
        require(step >= 0.0) { "step must be >= 0" }
    }

    /** The step actually used for one keyboard unit (a range without grid steps by 1). */
    internal val unit: Double get() = if (step > 0.0) step else 1.0

    /** Amount moved by the given [size] of key. */
    public fun amountOf(size: StepSize): Double = when (size) {
        StepSize.Normal -> unit
        StepSize.Large -> largeStep ?: roundTo(unit * 10.0, decimalsOf(unit))
        StepSize.Small -> smallStep ?: unit
    }

    public companion object {
        /** Range with no bounds and the given [step]. */
        public fun unbounded(step: Double = 1.0): NumberRange = NumberRange(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, step)
    }
}

/** Result of [scrubTo]: the (possibly eased) [value] and the snap [point] it is pulled to, if any. */
public data class ScrubResult(val value: Double, val point: Double? = null)

/** How a position in a range maps to a value (ui-sdk `scale`). */
public sealed interface NumberScale {
    /** Even spacing (default). */
    public data object Linear : NumberScale

    /** Each tenfold takes the same distance. Requires a positive `min`. */
    public data object Log : NumberScale

    /** Custom mapping: [to] maps a value into an even space, [from] maps it back. */
    public class Custom(public val to: (Double) -> Double, public val from: (Double) -> Double) : NumberScale
}

/** Magnitude of a keyboard step. */
public enum class StepSize { Small, Normal, Large }

/** Direction of a step. */
public enum class StepDirection { Up, Down }

/** Which bound a Home/End key goes to. */
public enum class BoundEnd { Min, Max }

/** A keyboard-derived move (ui-sdk `{ direction, size }` or `{ bound }`). */
public sealed interface StepMove {
    /** Move by [size] in [direction]. */
    public data class Step(val direction: StepDirection, val size: StepSize) : StepMove

    /** Jump to a bound. */
    public data class Bound(val end: BoundEnd) : StepMove
}
