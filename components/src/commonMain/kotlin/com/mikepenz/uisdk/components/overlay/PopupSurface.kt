package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.mikepenz.uisdk.components.common.PartRender

/** The least size asked of a popup's content box, which `PopupContent` does not hand to what is inside. */
internal class AskedSize {
    var width by mutableIntStateOf(0)
    var height by mutableIntStateOf(0)
}

/** Put behind the caller's modifier on the content box: remembers in [asked] what that modifier asked for. */
internal fun Modifier.recordAskedSize(asked: AskedSize): Modifier = layout { measurable, constraints ->
    asked.width = constraints.minWidth
    asked.height = constraints.minHeight
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/**
 * The inside of the content of a popup. The content box stays the library's node (slot, role, title, modality, focus
 * trap), so a [render] draws the surface inside it and gets an empty modifier; a size [asked] of the part is the size of
 * that surface.
 */
@Composable
internal fun <S> PopupSurface(render: PartRender<S>?, state: S, asked: AskedSize, content: @Composable () -> Unit) {
    if (render == null) {
        Column { content() }
        return
    }
    val sized = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(
                minWidth = asked.width.coerceIn(constraints.minWidth, constraints.maxWidth),
                minHeight = asked.height.coerceIn(constraints.minHeight, constraints.maxHeight),
            ),
        )
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    Box(sized, propagateMinConstraints = true) { render(Modifier, state, content) }
}
