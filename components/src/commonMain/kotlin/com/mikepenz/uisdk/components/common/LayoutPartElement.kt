package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * [PartElement] of a part whose element is a layout of its own. Without `render`, [layout] is the element. With it, the
 * app's element goes around [layout]: along an axis on which the part was given a size, [layout] takes all the room the
 * app's element gives its content, as it takes all of the part's size without one (a `Box` hands no minimum on).
 *
 * [library] and [wiring] are those of [PartElement]. [measured] is what reads the geometry of the layout, so it goes on
 * the layout in both cases.
 */
@Composable
internal fun <S> LayoutPartElement(
    render: PartRender<S>?,
    state: S,
    library: Modifier,
    wiring: Modifier,
    measured: Modifier = Modifier,
    layout: @Composable (modifier: Modifier) -> Unit,
) {
    if (render == null) {
        layout(library.reportingClears().then(wiring).then(measured))
        return
    }
    var given by remember { mutableStateOf(Constraints()) }
    PartElement(
        render,
        state,
        library = library.layout { measurable, constraints ->
            given = constraints
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        },
        wiring = wiring,
        content = {
            layout(
                Modifier.layout { measurable, constraints ->
                    val wide = given.hasFixedWidth && constraints.hasBoundedWidth
                    val tall = given.hasFixedHeight && constraints.hasBoundedHeight
                    val placeable = measurable.measure(
                        constraints.copy(
                            minWidth = if (wide) constraints.maxWidth else constraints.minWidth,
                            minHeight = if (tall) constraints.maxHeight else constraints.minHeight,
                        ),
                    )
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }.then(measured),
            )
        },
    )
}
