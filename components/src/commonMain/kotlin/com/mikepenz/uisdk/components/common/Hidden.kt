package com.mikepenz.uisdk.components.common

import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.unit.Constraints

/**
 * Keeps the children composed but takes no space and places none of them. They are still measured, with no room, so a
 * child moved here from a visible layout does not keep its old size.
 */
internal val HiddenMeasurePolicy: MeasurePolicy = MeasurePolicy { measurables, _ ->
    measurables.forEach { it.measure(Constraints.fixed(0, 0)) }
    layout(0, 0) {}
}
