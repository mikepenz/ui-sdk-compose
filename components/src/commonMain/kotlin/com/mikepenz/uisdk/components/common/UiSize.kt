package com.mikepenz.uisdk.components.common

/** A size along one axis: of a drawer's snap point or a resizable panel. */
public sealed interface UiSize {
    /** A share of the available space, `0.0` to `1.0`. */
    public data class Fraction(val value: Double) : UiSize

    /** A fixed size. */
    public data class Dp(val value: androidx.compose.ui.unit.Dp) : UiSize

    /** The content's own size. A drawer's snap points take it; a resizable panel does not. */
    public data object Content : UiSize
}
